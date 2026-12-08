// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.wikidata

import io.github.bombaclath97.ethically.core.normalizeName
import io.github.bombaclath97.ethically.importer.ownership.normalizeShare
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.useLines

private const val QLEVER_URL = "https://qlever.dev/api/wikidata"
private const val USER_AGENT = "ethically-importer/0.1 (open source ethical shopping project)"
private const val BATCH_SIZE = 50_000
private const val HTTP_OK = 200
private const val BYTES_PER_MB = 1_000_000
private const val MS_PER_S = 1000
private const val MAX_ATTEMPTS = 5

/** Appended by QLever to a 200 response whose export failed midway. */
private const val QLEVER_ERROR_MARKER = "An error has occurred while exporting the query result"
private const val TAIL_BYTES = 4096
private const val MISSING_LABELS_BATCH = 2000
private const val BASE_BACKOFF_S = 30L
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val HTTP_SERVER_ERROR = 500
private const val HTTP_BAD_GATEWAY = 502
private const val HTTP_UNAVAILABLE = 503
private const val HTTP_GATEWAY_TIMEOUT = 504

/** Rate limiting and transient server errors (QLever occasionally answers 500 under load). */
private val RETRYABLE =
    setOf(HTTP_TOO_MANY_REQUESTS, HTTP_SERVER_ERROR, HTTP_BAD_GATEWAY, HTTP_UNAVAILABLE, HTTP_GATEWAY_TIMEOUT)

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

/**
 * Business, company, enterprise, retail chain (and subclasses).
 * Not Q43229 "organization": in Wikidata even cities descend from it.
 */
const val ORG_ROOTS = "wd:Q4830453 wd:Q783794 wd:Q6881511 wd:Q507619"

/** Brand, trademark (and subclasses): what people find on the shelf. */
const val BRAND_ROOTS = "wd:Q431289 wd:Q167270"

/** Every node of the ownership graph. */
private const val GRAPH_ENTITIES = """
{ SELECT DISTINCT ?e WHERE {
  { ?e wdt:P749|wdt:P355|wdt:P176|wdt:P1716 ?x } UNION { ?x wdt:P749|wdt:P355|wdt:P176|wdt:P1716 ?e }
  UNION { ?x wdt:P127 ?e }
  UNION { ?e wdt:P127 ?y . ?y wdt:P31 ?c . ?c wdt:P279* wd:Q43229 }
} }
"""

/**
 * Notable companies and brands (at least one Wikipedia article), also when they have no owner:
 * so that "not found" really means "not on Wikidata" and independent companies show up as such.
 * Q43229 "organization" is taken only as a direct class: its subclass tree includes cities.
 */
private const val NOTABLE_ENTITIES = """
{ SELECT DISTINCT ?e WHERE {
  { VALUES ?root { $ORG_ROOTS $BRAND_ROOTS } ?rc wdt:P279* ?root . ?e wdt:P31 ?rc .
    ?e wikibase:sitelinks ?sl . FILTER(?sl > 0) }
  UNION { ?e wdt:P31 wd:Q43229 . ?e wikibase:sitelinks ?sl2 . FILTER(?sl2 > 0) }
} }
"""

/**
 * Italian, English and "mul" (Wikidata's default label valid in every language, increasingly used
 * instead of per-language copies). One query per language: the public QLever instance cuts exports
 * at 30 s, and a single query over all three languages gets close to it.
 */
private val LANGS = listOf("it", "en", "mul")

/**
 * The two entity sets are queried separately: QLever refuses (429) a single query over their union.
 * They overlap; duplicates are dropped when loading into SQLite.
 */
private val ENTITY_SETS = mapOf("graph" to GRAPH_ENTITIES, "notable" to NOTABLE_ENTITIES)

/**
 * Qualifiers that limit a statement to a territory: P518 applies to part, P276 location,
 * P3005 valid in place, P1001 applies to jurisdiction. Wikidata has no strong convention for
 * ownership statements, so all four are read.
 */
private const val TERRITORY_QUALIFIERS = "pq:P518|pq:P276|pq:P3005|pq:P1001"

/**
 * Only qualifier values that are places count as territory (P518 is also used for non-places,
 * e.g. a share class): country, sovereign state, continent, geographic region, supranational union, state.
 */
private const val PLACE_CLASSES = "wd:Q6256 wd:Q3624078 wd:Q5107 wd:Q82794 wd:Q1335818 wd:Q7275"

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
            SELECT ?s ?o (SAMPLE(?sh) AS ?share) (GROUP_CONCAT(DISTINCT STR(?place); SEPARATOR=" ") AS ?places)
            WHERE {
              ?s p:${prop.name} ?st . ?st ps:${prop.name} ?o . FILTER(isIRI(?o))
              MINUS { ?st pq:P582 ?end }
              MINUS { ?st wikibase:rank wikibase:DeprecatedRank }
              OPTIONAL { ?st pq:P1107 ?sh }
              OPTIONAL { ?st $TERRITORY_QUALIFIERS ?place . ?place wdt:P31 ?pt . VALUES ?pt { $PLACE_CLASSES } }
            } GROUP BY ?st ?s ?o
            """.trimIndent()
    } +
        ENTITY_SETS.flatMap { (set, entities) ->
            LANGS.flatMap { lang ->
                val filter = "FILTER(LANG(?l) = \"$lang\")"
                listOf(
                    "labels-$set-$lang" to "SELECT ?e ?l WHERE { $entities ?e rdfs:label ?l . $filter }",
                    "aliases-$set-$lang" to "SELECT ?e ?l WHERE { $entities ?e skos:altLabel ?l . $filter }",
                    "descriptions-$set-$lang" to "SELECT ?e ?l WHERE { $entities ?e schema:description ?l . $filter }",
                )
            } +
                listOf(
                    "classes-$set" to "SELECT ?e ?c WHERE { $entities ?e wdt:P31 ?c }",
                    // P452 industry: what criteria such as "armi" match on.
                    "industries-$set" to "SELECT ?e ?i WHERE { $entities ?e wdt:P452 ?i }",
                )
        } +
        mapOf(
            "org-classes" to "SELECT DISTINCT ?c WHERE { VALUES ?root { $ORG_ROOTS } ?c wdt:P279* ?root }",
            "brand-classes" to "SELECT DISTINCT ?c WHERE { VALUES ?root { $BRAND_ROOTS } ?c wdt:P279* ?root }",
            // Direct "subclass of" links between industries, so criteria can match sub-industries
            // (e.g. "firearms industry" under "arms industry"). The closure is computed when evaluating.
            "industry-superclasses" to "SELECT DISTINCT ?c ?p WHERE { ?x wdt:P452 ?c . ?c wdt:P279 ?p }",
        ) +
        // Names of the industries themselves, to explain criteria ("industry: defence industry").
        LANGS.associate { lang ->
            "industry-labels-$lang" to
                "SELECT ?e ?l WHERE { { SELECT DISTINCT ?e WHERE { ?x wdt:P452 ?e } } " +
                "?e rdfs:label ?l . FILTER(LANG(?l) = \"$lang\") }"
        }

fun defaultCacheDir(): Path =
    System.getenv("ETHICALLY_CACHE")?.let { Path(it) }
        ?: Path(System.getProperty("user.home"), "tmp", "ethically-cache")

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
                log("  $name: cached")
                continue
            }
            val started = System.currentTimeMillis()
            sendWithRetry(http, qleverRequest(query), file, name)
            val seconds = (System.currentTimeMillis() - started) / MS_PER_S
            log("  $name: ${file.fileSize() / BYTES_PER_MB} MB in ${seconds}s")
        }
    }

    private fun qleverRequest(query: String): HttpRequest =
        HttpRequest
            .newBuilder(URI(QLEVER_URL))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/tab-separated-values")
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString("query=" + URLEncoder.encode(PREFIXES + query, Charsets.UTF_8)))
            .build()

    /**
     * QLever is a shared academic service: on 429 (rate limited), 5xx or a truncated export wait and retry,
     * honouring Retry-After when present, otherwise backing off 30 s, 60 s, 120 s, ...
     */
    private fun sendWithRetry(
        http: HttpClient,
        request: HttpRequest,
        file: Path,
        name: String,
    ) {
        repeat(MAX_ATTEMPTS) { attempt ->
            val response = http.send(request, HttpResponse.BodyHandlers.ofFile(file))
            val status = response.statusCode()
            val truncated = status == HTTP_OK && isTruncated(file)
            if (status == HTTP_OK && !truncated) return
            file.deleteIfExists()
            val problem = if (truncated) "truncated result (QLever-side timeout)" else "HTTP $status"
            check((truncated || status in RETRYABLE) && attempt < MAX_ATTEMPTS - 1) { "QLever: $problem for $name" }
            val wait =
                response
                    .headers()
                    .firstValue("Retry-After")
                    .map { it.toLongOrNull() }
                    .orElse(null)
                    ?: (BASE_BACKOFF_S shl attempt)
            log("  $name: QLever $problem, retrying in ${wait}s (attempt ${attempt + 2}/$MAX_ATTEMPTS)")
            Thread.sleep(wait * MS_PER_S)
        }
    }

    /**
     * QLever streams results: when a query fails midway (e.g. timeout) it can only append an error
     * marker to the already-sent body, still with HTTP 200. Such a file must never be loaded.
     */
    private fun isTruncated(file: Path): Boolean {
        val size = file.fileSize()
        if (size == 0L) return true
        java.io.RandomAccessFile(file.toFile(), "r").use { raf ->
            val tail = ByteArray(minOf(size, TAIL_BYTES.toLong()).toInt())
            raf.seek(size - tail.size)
            raf.readFully(tail)
            return QLEVER_ERROR_MARKER in String(tail, Charsets.UTF_8)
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
            for (set in ENTITY_SETS.keys) {
                for (lang in LANGS) {
                    loadTexts(db, "labels-$set-$lang", "label", isAlias = false)
                    loadTexts(db, "aliases-$set-$lang", "label", isAlias = true)
                    loadTexts(db, "descriptions-$set-$lang", "description", isAlias = null)
                }
                loadPairs(db, "classes-$set", "INSERT OR IGNORE INTO class(entity, class) VALUES (?, ?)")
                loadPairs(db, "industries-$set", "INSERT OR IGNORE INTO industry(entity, industry) VALUES (?, ?)")
            }
            loadPairs(db, "org-classes", "INSERT OR IGNORE INTO org_class(class) VALUES (?)")
            loadPairs(db, "brand-classes", "INSERT OR IGNORE INTO brand_class(class) VALUES (?)")
            loadPairs(
                db,
                "industry-superclasses",
                "INSERT OR IGNORE INTO industry_superclass(class, superclass) VALUES (?, ?)",
            )
            LANGS.forEach { lang -> loadTexts(db, "industry-labels-$lang", "label", isAlias = false) }
            db.commit()
            db.createStatement().use { st ->
                // A "brand" edge only means ownership when the subject is an organization,
                // not a product or another brand (e.g. "Crunchy Bar White" -> brand "Crunchy").
                st.executeUpdate(
                    """
                    DELETE FROM edge WHERE prop = 'P1716' AND (
                      owner NOT IN (SELECT c.entity FROM class c JOIN org_class o ON o.class = c.class)
                      OR owner IN (SELECT c.entity FROM class c JOIN brand_class b ON b.class = c.class))
                    """.trimIndent(),
                )
                db.commit()
                log("  indexes...")
                INDEXES.forEach(st::executeUpdate)
                db.commit()
            }
        }
        log("  ${dbPath.fileSize() / BYTES_PER_MB} MB -> $dbPath")
    }

    private fun loadEdges(db: Connection) {
        db.prepareStatement("INSERT INTO edge(owned, prop, owner, share, places) VALUES (?, ?, ?, ?, ?)").use { ps ->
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
                        val places =
                            QID_IN_TEXT
                                .findAll(
                                    cols.getOrNull(3).orEmpty(),
                                ).joinToString(" ") { it.groupValues[1] }
                        if (places.isNotEmpty()) ps.setString(5, places) else ps.setNull(5, java.sql.Types.VARCHAR)
                        ps.addBatch()
                        true
                    }
                log("  edge ${prop.name}: $n")
            }
        }
    }

    /**
     * Second pass for organizations and brands left without a name. On the public QLever instance the
     * label queries miss recently edited items (seen with items created in 2026-12): its LANG() filter
     * does not see them, while the same labels come back unfiltered. So ask by id without the filter,
     * in batches, and keep only our languages here. Cached unless [refresh].
     */
    fun fillMissingLabels(refresh: Boolean) {
        DriverManager.getConnection("jdbc:sqlite:$dbPath").use { db ->
            val missing = unlabeledOrgsAndBrands(db)
            log("  organizations and brands without a name: ${missing.size}")
            val http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
            db.autoCommit = false
            missing.chunked(MISSING_LABELS_BATCH).forEachIndexed { i, ids ->
                val name = "labels-missing-$i"
                val file = rawDir.resolve("$name.tsv")
                if (refresh || !file.exists()) {
                    // No LANG() filter here: QLever's language filter is what misses these items.
                    val query = "SELECT ?e ?l WHERE { VALUES ?e { ${ids.joinToString(
                        " ",
                    ) { "wd:Q$it" }} } ?e rdfs:label ?l }"
                    sendWithRetry(http, qleverRequest(query), file, name)
                }
                loadTexts(db, name, "label", isAlias = false, langs = LANGS)
            }
            db.commit()
        }
    }

    private fun unlabeledOrgsAndBrands(db: Connection): List<Long> =
        db.createStatement().use { st ->
            st
                .executeQuery(
                    """
                    WITH g AS (SELECT owned AS e FROM edge UNION SELECT owner FROM edge)
                    SELECT e FROM g WHERE NOT EXISTS (SELECT 1 FROM label l WHERE l.entity = g.e)
                    AND EXISTS (SELECT 1 FROM class c WHERE c.entity = g.e AND (
                      c.class IN (SELECT class FROM org_class) OR c.class IN (SELECT class FROM brand_class)))
                    ORDER BY e
                    """.trimIndent(),
                ).use { rs -> generateSequence { if (rs.next()) rs.getLong(1) else null }.toList() }
        }

    /** isAlias: true/false for the label table, null for descriptions. */
    private fun loadTexts(
        db: Connection,
        file: String,
        table: String,
        isAlias: Boolean?,
        langs: List<String>? = null,
    ) {
        val sql =
            if (isAlias == null) {
                "INSERT OR IGNORE INTO description(entity, lang, text) VALUES (?, ?, ?)"
            } else {
                "INSERT OR IGNORE INTO label(entity, lang, text, norm, alias) VALUES (?, ?, ?, ?, ?)"
            }
        db.prepareStatement(sql).use { ps ->
            val n =
                forEachRow(file, ps) { cols ->
                    val e = qid(cols[0]) ?: return@forEachRow false
                    val (text, lang) = literal(cols.getOrNull(1) ?: return@forEachRow false) ?: return@forEachRow false
                    if (langs != null && lang !in langs) return@forEachRow false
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
        "CREATE TABLE edge (owned INTEGER NOT NULL, prop TEXT NOT NULL, owner INTEGER NOT NULL, share REAL, " +
            "places TEXT)",
        "CREATE TABLE label (entity INTEGER NOT NULL, lang TEXT NOT NULL, text TEXT NOT NULL, " +
            "norm TEXT NOT NULL, alias INTEGER NOT NULL)",
        "CREATE TABLE description (entity INTEGER NOT NULL, lang TEXT NOT NULL, text TEXT NOT NULL)",
        "CREATE TABLE class (entity INTEGER NOT NULL, class INTEGER NOT NULL)",
        // Unique keys: the two entity sets overlap, INSERT OR IGNORE drops the duplicates.
        "CREATE UNIQUE INDEX label_unique ON label(entity, lang, text, alias)",
        "CREATE UNIQUE INDEX description_unique ON description(entity, lang)",
        "CREATE UNIQUE INDEX class_unique ON class(entity, class)",
        "CREATE TABLE org_class (class INTEGER PRIMARY KEY)",
        "CREATE TABLE brand_class (class INTEGER PRIMARY KEY)",
        "CREATE TABLE industry (entity INTEGER NOT NULL, industry INTEGER NOT NULL, PRIMARY KEY (entity, industry))",
        "CREATE TABLE industry_superclass (class INTEGER NOT NULL, superclass INTEGER NOT NULL, " +
            "PRIMARY KEY (class, superclass))",
    )

private val INDEXES =
    listOf(
        "CREATE INDEX edge_owned ON edge(owned)",
        "CREATE INDEX edge_owner ON edge(owner)",
        "CREATE INDEX label_norm ON label(norm)",
        "CREATE INDEX label_entity ON label(entity)",
        "CREATE INDEX description_entity ON description(entity)",
    )

/** QIDs inside the GROUP_CONCAT of place IRIs, e.g. "http://www.wikidata.org/entity/Q30 .../Q16". */
private val QID_IN_TEXT = Regex("""entity/Q(\d+)""")
private val QID_IRI = Regex("""^<http://www\.wikidata\.org/entity/Q(\d+)>$""")
private val LITERAL = Regex("""^"(.*)"@([a-zA-Z-]+)$""")
private val NUMBER = Regex("""^"?([-+0-9.eE]+)"?(\^\^.*)?$""")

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

/** Lowercase, no accents, punctuation collapsed: "L'Étoile Paris" -> "l etoile paris". Same as the app's. */
fun normalize(text: String): String = normalizeName(text)
