package org.chifinanzi.importer.wikidata

import org.chifinanzi.importer.ownership.normalizeShare
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.text.Normalizer
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.useLines

private const val QLEVER_URL = "https://qlever.dev/api/wikidata"
private const val USER_AGENT = "chifinanzi-importer/0.1 (open source ethical shopping project)"
private const val BATCH_SIZE = 50_000
private const val HTTP_OK = 200
private const val BYTES_PER_MB = 1_000_000
private const val MS_PER_S = 1000

private const val PREFIXES = """
PREFIX wd: <http://www.wikidata.org/entity/>
PREFIX wdt: <http://www.wikidata.org/prop/direct/>
PREFIX p: <http://www.wikidata.org/prop/>
PREFIX ps: <http://www.wikidata.org/prop/statement/>
PREFIX pq: <http://www.wikidata.org/prop/qualifier/>
PREFIX wikibase: <http://wikiba.se/ontology#>
PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
PREFIX skos: <http://www.w3.org/2004/02/skos/core#>
PREFIX schema: <http://schema.org/>
"""

/** Every entity that takes part in the ownership graph. */
private const val GRAPH_ENTITIES = """
{ SELECT DISTINCT ?e WHERE {
  { ?e wdt:P749|wdt:P355|wdt:P176|wdt:P1716 ?x } UNION { ?x wdt:P749|wdt:P355|wdt:P176|wdt:P1716 ?e }
  UNION { ?x wdt:P127 ?e }
  UNION { ?e wdt:P127 ?y . ?y wdt:P31 ?c . ?c wdt:P279* wd:Q43229 }
} }
"""

/**
 * Business, company, enterprise (and subclasses).
 * Not Q43229 "organization": in Wikidata even cities descend from it.
 */
const val ORG_ROOTS = "wd:Q4830453 wd:Q783794 wd:Q6881511"

/** Brand, trademark (and subclasses): what people find on the shelf. */
const val BRAND_ROOTS = "wd:Q431289 wd:Q167270"

/**
 * Ownership properties. Each edge is stored as (owned -> owner); `inverse` marks properties
 * where the subject is the owner (P355 has subsidiary, P1716 brand).
 */
private enum class OwnershipProperty(
    val inverse: Boolean,
) {
    P127(false), // owned by
    P749(false), // parent organization
    P176(false), // manufacturer
    P355(true), // has subsidiary
    P1716(true), // brand
}

private val QUERIES: Map<String, String> =
    OwnershipProperty.entries.associate { prop ->
        "edges-${prop.name}" to
            """
            SELECT ?s ?o ?share WHERE {
              ?s p:${prop.name} ?st . ?st ps:${prop.name} ?o . FILTER(isIRI(?o))
              MINUS { ?st pq:P582 ?end }
              MINUS { ?st wikibase:rank wikibase:DeprecatedRank }
              OPTIONAL { ?st pq:P1107 ?share }
            }
            """.trimIndent()
    } +
        mapOf(
            "labels" to
                "SELECT ?e ?l WHERE { $GRAPH_ENTITIES ?e rdfs:label ?l . " +
                "FILTER(LANG(?l) = \"it\" || LANG(?l) = \"en\") }",
            "aliases" to
                "SELECT ?e ?l WHERE { $GRAPH_ENTITIES ?e skos:altLabel ?l . " +
                "FILTER(LANG(?l) = \"it\" || LANG(?l) = \"en\") }",
            "descriptions" to
                "SELECT ?e ?l WHERE { $GRAPH_ENTITIES ?e schema:description ?l . " +
                "FILTER(LANG(?l) = \"it\" || LANG(?l) = \"en\") }",
            "classes" to "SELECT ?e ?c WHERE { $GRAPH_ENTITIES ?e wdt:P31 ?c }",
            "org-classes" to "SELECT DISTINCT ?c WHERE { VALUES ?root { $ORG_ROOTS } ?c wdt:P279* ?root }",
            "brand-classes" to "SELECT DISTINCT ?c WHERE { VALUES ?root { $BRAND_ROOTS } ?c wdt:P279* ?root }",
        )

fun defaultCacheDir(): Path =
    System.getenv("CHIFINANZI_CACHE")?.let { Path(it) }
        ?: Path(System.getProperty("user.home"), "tmp", "chifinanzi-cache")

/** Downloads the ownership graph from QLever as TSV, then compacts it into a SQLite file. */
class Snapshot(
    private val cacheDir: Path,
    private val log: (String) -> Unit,
) {
    private val rawDir = cacheDir.resolve("wikidata-raw")
    val dbPath: Path = cacheDir.resolve("wikidata.sqlite")

    fun download(refresh: Boolean) {
        rawDir.createDirectories()
        val http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
        for ((name, query) in QUERIES) {
            val file = rawDir.resolve("$name.tsv")
            if (file.exists() && !refresh) {
                log("  $name: in cache")
                continue
            }
            val started = System.currentTimeMillis()
            val request =
                HttpRequest
                    .newBuilder(URI(QLEVER_URL))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/tab-separated-values")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(
                        HttpRequest.BodyPublishers.ofString(
                            "query=" + URLEncoder.encode(PREFIXES + query, Charsets.UTF_8),
                        ),
                    ).build()
            val response = http.send(request, HttpResponse.BodyHandlers.ofFile(file))
            check(response.statusCode() == HTTP_OK) {
                file.deleteIfExists()
                "QLever ha risposto ${response.statusCode()} per $name"
            }
            val seconds = (System.currentTimeMillis() - started) / MS_PER_S
            log("  $name: ${file.fileSize() / BYTES_PER_MB} MB in ${seconds}s")
        }
    }

    fun build() {
        dbPath.deleteIfExists()
        DriverManager.getConnection("jdbc:sqlite:$dbPath").use { db ->
            db.createStatement().use { st ->
                st.executeUpdate("PRAGMA journal_mode = OFF")
                st.executeUpdate("PRAGMA synchronous = OFF")
                SCHEMA.forEach(st::executeUpdate)
            }
            db.autoCommit = false
            loadEdges(db)
            loadTexts(db, "labels", "label", isAlias = false)
            loadTexts(db, "aliases", "label", isAlias = true)
            loadTexts(db, "descriptions", "description", isAlias = null)
            loadPairs(db, "classes", "INSERT INTO class(entity, class) VALUES (?, ?)")
            loadPairs(db, "org-classes", "INSERT OR IGNORE INTO org_class(class) VALUES (?)")
            loadPairs(db, "brand-classes", "INSERT OR IGNORE INTO brand_class(class) VALUES (?)")
            db.commit()
            db.createStatement().use { st ->
                // A "brand" edge only means ownership when the subject is an organization,
                // not a product or another brand (e.g. "Kinder Bueno White" -> brand "Kinder").
                st.executeUpdate(
                    """
                    DELETE FROM edge WHERE prop = 'P1716' AND (
                      owner NOT IN (SELECT c.entity FROM class c JOIN org_class o ON o.class = c.class)
                      OR owner IN (SELECT c.entity FROM class c JOIN brand_class b ON b.class = c.class))
                    """.trimIndent(),
                )
                db.commit()
                log("  indici...")
                INDEXES.forEach(st::executeUpdate)
                db.commit()
            }
        }
        log("  ${dbPath.fileSize() / BYTES_PER_MB} MB -> $dbPath")
    }

    private fun loadEdges(db: Connection) {
        db.prepareStatement("INSERT INTO edge(owned, prop, owner, share) VALUES (?, ?, ?, ?)").use { ps ->
            for (prop in OwnershipProperty.entries) {
                val n =
                    forEachRow("edges-${prop.name}", ps) { cols ->
                        val s = qid(cols[0]) ?: return@forEachRow false
                        val o = qid(cols[1]) ?: return@forEachRow false
                        ps.setLong(1, if (prop.inverse) o else s)
                        ps.setString(2, prop.name)
                        ps.setLong(3, if (prop.inverse) s else o)
                        val share = normalizeShare(cols.getOrNull(2)?.let(::number))
                        if (share != null) ps.setDouble(4, share) else ps.setNull(4, java.sql.Types.REAL)
                        ps.addBatch()
                        true
                    }
                log("  edge ${prop.name}: $n")
            }
        }
    }

    /** isAlias: true/false for the label table, null for descriptions. */
    private fun loadTexts(
        db: Connection,
        file: String,
        table: String,
        isAlias: Boolean?,
    ) {
        val sql =
            if (isAlias == null) {
                "INSERT INTO description(entity, lang, text) VALUES (?, ?, ?)"
            } else {
                "INSERT INTO label(entity, lang, text, norm, alias) VALUES (?, ?, ?, ?, ?)"
            }
        db.prepareStatement(sql).use { ps ->
            val n =
                forEachRow(file, ps) { cols ->
                    val e = qid(cols[0]) ?: return@forEachRow false
                    val (text, lang) = literal(cols.getOrNull(1) ?: return@forEachRow false) ?: return@forEachRow false
                    ps.setLong(1, e)
                    ps.setString(2, lang)
                    ps.setString(3, text)
                    if (isAlias != null) {
                        ps.setString(4, normalize(text))
                        ps.setInt(5, if (isAlias) 1 else 0)
                    }
                    ps.addBatch()
                    true
                }
            log("  $table ($file): $n")
        }
    }

    private fun loadPairs(
        db: Connection,
        file: String,
        sql: String,
    ) {
        db.prepareStatement(sql).use { ps ->
            val n =
                forEachRow(file, ps) { cols ->
                    val ids = cols.map { qid(it) ?: return@forEachRow false }
                    ids.forEachIndexed { i, id -> ps.setLong(i + 1, id) }
                    ps.addBatch()
                    true
                }
            log("  $file: $n")
        }
    }

    /**
     * Streams a TSV (skipping the header); [row] returns true when it added a batch entry to [ps].
     * The batch is flushed every [BATCH_SIZE] rows and at the end.
     */
    private fun forEachRow(
        file: String,
        ps: PreparedStatement,
        row: (List<String>) -> Boolean,
    ): Int {
        var count = 0
        rawDir.resolve("$file.tsv").useLines { lines ->
            lines.drop(1).forEach { line ->
                if (row(line.split('\t')) && ++count % BATCH_SIZE == 0) ps.executeBatch()
            }
        }
        ps.executeBatch()
        return count
    }
}

private val SCHEMA =
    listOf(
        "CREATE TABLE edge (owned INTEGER NOT NULL, prop TEXT NOT NULL, owner INTEGER NOT NULL, share REAL)",
        "CREATE TABLE label (entity INTEGER NOT NULL, lang TEXT NOT NULL, text TEXT NOT NULL, " +
            "norm TEXT NOT NULL, alias INTEGER NOT NULL)",
        "CREATE TABLE description (entity INTEGER NOT NULL, lang TEXT NOT NULL, text TEXT NOT NULL)",
        "CREATE TABLE class (entity INTEGER NOT NULL, class INTEGER NOT NULL)",
        "CREATE TABLE org_class (class INTEGER PRIMARY KEY)",
        "CREATE TABLE brand_class (class INTEGER PRIMARY KEY)",
    )

private val INDEXES =
    listOf(
        "CREATE INDEX edge_owned ON edge(owned)",
        "CREATE INDEX edge_owner ON edge(owner)",
        "CREATE INDEX label_norm ON label(norm)",
        "CREATE INDEX label_entity ON label(entity)",
        "CREATE INDEX description_entity ON description(entity)",
        "CREATE INDEX class_entity ON class(entity)",
    )

private val QID_IRI = Regex("""^<http://www\.wikidata\.org/entity/Q(\d+)>$""")
private val LITERAL = Regex("""^"(.*)"@([a-zA-Z-]+)$""")
private val NUMBER = Regex("""^"?([-+0-9.eE]+)"?(\^\^.*)?$""")
private val DIACRITICS = Regex("""\p{M}+""")
private val NON_ALNUM = Regex("""[^a-z0-9]+""")

fun qid(iri: String): Long? =
    QID_IRI
        .find(iri)
        ?.groupValues
        ?.get(1)
        ?.toLong()

private fun number(cell: String): Double? =
    NUMBER
        .find(cell)
        ?.groupValues
        ?.get(1)
        ?.toDoubleOrNull()

/** Parses a TSV literal like "L\"Oréal"@it into (text, lang). */
private fun literal(cell: String): Pair<String, String>? {
    val m = LITERAL.find(cell) ?: return null
    val text =
        m.groupValues[1]
            .replace("\\\"", "\"")
            .replace("\\t", " ")
            .replace("\\n", " ")
            .replace("\\\\", "\\")
    return text to m.groupValues[2]
}

/** Lowercase, no accents, punctuation collapsed: "L'Oréal Paris" -> "l oreal paris". */
fun normalize(text: String): String =
    Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .lowercase()
        .replace(NON_ALNUM, " ")
        .trim()
