// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.claims

import io.github.bombaclath97.ethically.importer.ownership.OwnershipResolver
import io.github.bombaclath97.ethically.importer.wikidata.normalize
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

private const val USER_AGENT = "ethically-importer/0.1 (open source ethical shopping project)"
private const val ARTICLE = "List of companies operating in West Bank settlements"
private const val TITLES_PER_REQUEST = 50
private val json = Json { ignoreUnknownKeys = true }

/** Words that say nothing about which company it is. */
private val LEGAL_WORDS =
    setOf(
        "ltd",
        "limited",
        "inc",
        "plc",
        "sa",
        "s a",
        "nv",
        "ag",
        "gmbh",
        "llc",
        "corp",
        "corporation",
        "co",
        "company",
        "group",
        "holdings",
        "the",
        "and",
        "of",
        "israel",
    )
private val LEGAL_SUFFIX = Regex("""(\s+(ltd|limited|inc|plc|s\s?a|n\s?v|ag|gmbh|llc|corp|corporation|co))+$""")

/** One edition of the OHCHR database as transcribed on Wikipedia. */
data class OhchrEdition(
    val year: Int,
    /** Marker of the Wikipedia section holding the table. */
    val section: String,
    /** Official UN document and publication date. */
    val document: String,
    val documentUrl: String,
    val published: String,
)

const val DEFAULT_OHCHR_EDITION = 2025
private const val EDITION_2026 = 2026

val OHCHR_EDITIONS =
    mapOf(
        DEFAULT_OHCHR_EDITION to
            OhchrEdition(
                year = DEFAULT_OHCHR_EDITION,
                section = "(2025)",
                document = "A/HRC/60/19",
                documentUrl = "https://www.un.org/unispal/wp-content/uploads/2025/09/a-hrc-60-19-aev.pdf",
                published = "2025-09-26",
            ),
        EDITION_2026 to
            OhchrEdition(
                year = EDITION_2026,
                section = "(2026)",
                document = "A/HRC/63/20",
                documentUrl = "https://docs.un.org/en/A/HRC/63/20",
                published = "2026-09-25",
            ),
    )

private const val OHCHR_DATABASE_PAGE =
    "https://www.ohchr.org/en/hr-bodies/hrc/regular-sessions/session31/database-hrc3136"
private const val OHCHR_DATABASE_ARCHIVE = "https://web.archive.org/web/20260901144949/$OHCHR_DATABASE_PAGE"

data class ImportResult(
    val claims: List<Claim>,
    val wikipediaRevision: Long,
)

/**
 * Builds the "occupazione" claims from the Wikipedia transcription (CC BY-SA 4.0) of the OHCHR
 * database of business enterprises involved in Israeli settlements, linking each enterprise to
 * Wikidata: through the Wikipedia article it links when possible, otherwise by name.
 */
class OhchrImport(
    private val resolver: OwnershipResolver,
) {
    private val http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()

    /** [localWikitext]: use this text instead of the live article (to check a table before publishing it). */
    fun run(
        edition: OhchrEdition,
        localWikitext: String? = null,
    ): ImportResult {
        val (revision, wikitext) = localWikitext?.let { 0L to it } ?: fetchArticle()
        val rows = WikiTable.parse(wikitext, edition.section)
        val enQids = qidsFor("en", rows.mapNotNull { it.enwikiTitle })
        val heQids = qidsFor("he", rows.mapNotNull { it.hewikiTitle })
        val claims =
            rows.map { row ->
                val (qid, how) = identify(row, enQids, heQids)
                Claim(
                    id = "ohchr-${edition.year}-%03d".format(row.number),
                    subject = qid,
                    subjectName = row.name,
                    subjectMatch = how,
                    fact =
                        Fact(
                            "listed_in",
                            "ohchr-settlements-db",
                            edition.year,
                            row.activities,
                            row.homeState,
                            row.involvement,
                        ),
                    evidence =
                        listOf(
                            ClaimEvidence(edition.documentUrl, note = "UN report ${edition.document}, annex I"),
                            ClaimEvidence(OHCHR_DATABASE_PAGE, OHCHR_DATABASE_ARCHIVE, "OHCHR database page"),
                            ClaimEvidence(
                                "https://en.wikipedia.org/w/index.php?oldid=$revision",
                                note = "Wikipedia transcription \"$ARTICLE\" (CC BY-SA 4.0), row ${row.number}",
                            ),
                        ),
                    observed = edition.published,
                )
            }
        return ImportResult(claims, revision)
    }

    private fun identify(
        row: OhchrRow,
        enQids: Map<String, String>,
        heQids: Map<String, String>,
    ): Pair<String?, SubjectMatch> {
        val viaEnwiki =
            row.enwikiTitle?.let { title ->
                enQids[title]?.let { qid ->
                    val sure = sharesAWord(row.name, title)
                    qid to if (sure) SubjectMatch.ENWIKI_LINK else SubjectMatch.ENWIKI_LINK_UNCERTAIN
                }
            }
        val viaHewiki = row.hewikiTitle?.let { title -> heQids[title]?.let { it to SubjectMatch.HEWIKI_LINK } }
        val inSource = row.qid?.let { it to SubjectMatch.QID_IN_SOURCE }
        return inSource ?: viaEnwiki ?: viaHewiki ?: byName(row.name)
    }

    /** Last resort: a single Wikidata candidate for the name without its legal form. */
    private fun byName(name: String): Pair<String?, SubjectMatch> {
        val r = resolver.resolve(stripLegalSuffix(name))
        return if (r.qid != null && r.candidates == 1) r.qid to SubjectMatch.NAME else null to SubjectMatch.NONE
    }

    /** Wikitext and revision id of the article. */
    private fun fetchArticle(): Pair<Long, String> {
        val page =
            api(
                "en",
                "action=query&prop=revisions&rvprop=content%7Cids&rvslots=main&redirects=1&titles=${enc(ARTICLE)}",
            ).getValue("query")
                .jsonObject
                .getValue("pages")
                .jsonObject.values
                .first()
                .jsonObject
        val rev =
            page
                .getValue("revisions")
                .jsonArray
                .first()
                .jsonObject
        val text =
            rev
                .getValue("slots")
                .jsonObject
                .getValue("main")
                .jsonObject
                .getValue("*")
                .jsonPrimitive.content
        return rev
            .getValue("revid")
            .jsonPrimitive.content
            .toLong() to text
    }

    /** Wikipedia title (as written in the link) -> Wikidata QID, following normalization and redirects. */
    private fun qidsFor(
        lang: String,
        titles: List<String>,
    ): Map<String, String> =
        titles
            .distinct()
            .chunked(TITLES_PER_REQUEST)
            .flatMap { batch ->
                val q =
                    api(
                        lang,
                        "action=query&redirects=1&prop=pageprops&ppprop=wikibase_item&titles=${enc(
                            batch.joinToString("|"),
                        )}",
                    ).getValue("query")
                        .jsonObject
                val renamed = (renames(q, "normalized") + renames(q, "redirects"))
                val qidByFinal =
                    q
                        .getValue("pages")
                        .jsonObject.values
                        .mapNotNull { p ->
                            val o = p.jsonObject
                            val qid =
                                o["pageprops"]
                                    ?.jsonObject
                                    ?.get("wikibase_item")
                                    ?.jsonPrimitive
                                    ?.content
                            qid?.let { o.getValue("title").jsonPrimitive.content to it }
                        }.toMap()
                batch.mapNotNull { original ->
                    var t = original
                    repeat(2) { t = renamed[t] ?: t } // normalization, then redirect
                    qidByFinal[t]?.let { original to it }
                }
            }.toMap()

    private fun renames(
        query: JsonObject,
        key: String,
    ): Map<String, String> =
        query[key]?.jsonArray.orEmpty().associate {
            it.jsonObject
                .getValue("from")
                .jsonPrimitive.content to
                it.jsonObject
                    .getValue("to")
                    .jsonPrimitive.content
        }

    private fun api(
        lang: String,
        params: String,
    ): JsonObject {
        val request =
            HttpRequest
                .newBuilder(URI("https://$lang.wikipedia.org/w/api.php?format=json&$params"))
                .header("User-Agent", USER_AGENT)
                .GET()
                .build()
        return json.parseToJsonElement(http.send(request, HttpResponse.BodyHandlers.ofString()).body()).jsonObject
    }

    private fun enc(s: String) = URLEncoder.encode(s, Charsets.UTF_8)
}

/** "Example Inc." -> "Example", "Ejemplo Actividades ... S.A." -> "Ejemplo Actividades ..." */
fun stripLegalSuffix(name: String): String {
    val n = normalize(name)
    return LEGAL_SUFFIX.replace(n, "").trim().ifEmpty { n }
}

/** True if the two share at least one meaningful word ("Bank Example B.M." / "Bank Example"). */
fun sharesAWord(
    a: String,
    b: String,
): Boolean {
    fun words(s: String) = normalize(s).split(' ').filter { it.length > 1 && it !in LEGAL_WORDS }.toSet()
    return words(a).intersect(words(b)).isNotEmpty()
}
