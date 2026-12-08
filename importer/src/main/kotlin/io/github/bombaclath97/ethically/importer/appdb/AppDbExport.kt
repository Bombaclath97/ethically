// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.appdb

import io.github.bombaclath97.ethically.core.AppDatabase
import io.github.bombaclath97.ethically.core.normalizeName
import io.github.bombaclath97.ethically.importer.claims.Claim
import io.github.bombaclath97.ethically.importer.criteria.Criterion
import io.github.bombaclath97.ethically.importer.criteria.Evaluator
import io.github.bombaclath97.ethically.importer.criteria.Match
import io.github.bombaclath97.ethically.importer.criteria.Outcome
import io.github.bombaclath97.ethically.importer.ownership.BUSINESS_WORDS
import io.github.bombaclath97.ethically.importer.ownership.RawEdge
import io.github.bombaclath97.ethically.importer.ownership.Territory
import io.github.bombaclath97.ethically.importer.ownership.classifyControl
import io.github.bombaclath97.ethically.importer.wikidata.SnapshotDb
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeText

private const val BATCH = 10_000
private const val EN = "en"

/** Label language preference, as in [SnapshotDb.label]: Italian, English, then "mul". */
private val LABEL_LANGS = listOf("it", "en", "mul")

data class ExportStats(
    val entities: Int,
    val names: Int,
    val controllers: Int,
    val findings: Int,
)

/** One fact that makes a criterion fire on a company, with its texts in every language. */
private class ExportFinding(
    val entity: Long,
    val criterion: String,
    val outcome: Outcome,
    val source: String,
    /** lang -> (reason, detail). */
    val texts: MutableMap<String, Pair<String, String>> = mutableMapOf(),
)

/** One searchable name of an entity, before ranking. */
private data class NameHit(
    val norm: String,
    val entity: Long,
    val viaAlias: Boolean,
)

/**
 * Builds the app database ([AppDatabase]) from the snapshot, the criteria and the claims.
 *
 * The same rules as `verdict` are applied, once, in bulk: which edges mean control ([classifyControl]
 * on [territory]) and which facts make a criterion fire ([Evaluator], on each company alone; the app
 * then unites them along the chain). Kept: every company that controls or is controlled by another,
 * and every company with a finding.
 */
class AppDbExport(
    private val snapshot: SnapshotDb,
    private val criteria: List<Criterion>,
    private val claims: Map<Long, List<Claim>>,
    private val territory: Territory = Territory.ITALY,
    private val log: (String) -> Unit = {},
) {
    private val langs = (listOf(EN) + criteria.flatMap { it.translations.keys }).distinct()

    fun run(out: Path): ExportStats {
        val degree = HashMap<Long, Int>()
        val controllers = controllers(degree)
        log("Control edges: ${controllers.values.sumOf { it.size }} on ${controllers.size} entities")
        val findings = findings()
        log("Findings: ${findings.size}")
        val candidates = HashSet<Long>(controllers.keys)
        controllers.values.forEach(candidates::addAll)
        findings.forEach { candidates += it.entity }
        val described = HashSet<Long>()
        val orgLike = orgLike(candidates, described)
        val kept = kept(controllers, findings, orgLike)
        val keptControllers = controllers.filterKeys { it in kept }
        log("Entities kept: ${kept.size} (of ${candidates.size} in the graph)")
        val (labels, names) = labelsAndNames(kept)
        val ranked = rank(names, orgLike, described, degree)
        log("Names: ${ranked.size}")
        write(out, kept, labels, ranked, keptControllers, findings)
        return ExportStats(kept.size, ranked.size, keptControllers.values.sumOf { it.size }, findings.size)
    }

    /**
     * What the app needs: companies and brands that are controlled by someone, companies with a finding,
     * and everyone above them in the chain. The rest of the graph (stadiums, paintings, railway stations
     * owned by companies...) is not something people buy.
     */
    private fun kept(
        controllers: Map<Long, List<Long>>,
        findings: List<ExportFinding>,
        orgLike: Set<Long>,
    ): Set<Long> {
        val kept = HashSet<Long>()
        val queue = ArrayDeque<Long>()
        controllers.keys.filterTo(queue) { it in orgLike }
        findings.mapTo(queue) { it.entity }
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (kept.add(id)) controllers[id]?.let(queue::addAll)
        }
        return kept
    }

    /** Organization-like entities among [candidates]: by class (company, brand) or by description. */
    private fun orgLike(
        candidates: Set<Long>,
        /**
         * Filled with the candidates that are surely businesses: brands, and those whose description reads like
         * one ("multinational", "brand"...). Other "organizations" include schools and clubs.
         */
        described: MutableSet<Long>,
    ): Set<Long> {
        val orgLike = HashSet<Long>()
        snapshot.companiesAndBrands().filterTo(orgLike) { it in candidates }
        snapshot.brands().filterTo(described) { it in candidates }
        snapshot.scan("SELECT entity, text FROM description") { rs ->
            val id = rs.getLong(1)
            if (id in candidates && BUSINESS_WORDS.containsMatchIn(rs.getString(2))) described += id
        }
        return orgLike + described
    }

    /** entity -> the entities controlling it, deduplicated; fills [degree] (edges per entity) on the way. */
    private fun controllers(degree: MutableMap<Long, Int>): Map<Long, List<Long>> {
        log("Loading the ownership graph...")
        val notOwners = snapshot.notOwners()
        val companies = snapshot.companies()
        val byOwned = HashMap<Long, MutableList<RawEdge>>()
        snapshot.scan("SELECT DISTINCT owned, owner, prop, share, places FROM edge WHERE owner != owned") { rs ->
            val owned = rs.getLong(1)
            val owner = rs.getLong(2)
            degree.merge(owned, 1, Int::plus)
            degree.merge(owner, 1, Int::plus)
            if (owner in notOwners) return@scan
            val share = rs.getDouble(4).takeUnless { rs.wasNull() }
            val places =
                rs
                    .getString(5)
                    ?.split(' ')
                    ?.map(String::toLong)
                    ?.toSet()
                    .orEmpty()
            byOwned.getOrPut(owned) { mutableListOf() } += RawEdge(owned, owner, rs.getString(3), share, places)
        }
        log("Classifying ${byOwned.size} owned entities...")
        return byOwned
            .mapValues { (owned, edges) ->
                classifyControl(edges, territory, owned in companies)
                    .filter { it.controlling }
                    .map { it.edge.owner }
                    .distinct()
            }.filterValues { it.isNotEmpty() }
    }

    /** Every finding of every criterion on every company that has facts (industries or claims). */
    private fun findings(): List<ExportFinding> {
        log("Evaluating criteria...")
        val industries = HashMap<Long, MutableSet<Long>>()
        snapshot.scan("SELECT entity, industry FROM industry") { rs ->
            industries.getOrPut(rs.getLong(1)) { mutableSetOf() } += rs.getLong(2)
        }
        val superclasses = snapshot.industrySuperclasses()
        val evaluators =
            langs.associateWith { lang ->
                val labels = HashMap<Long, String>()
                Evaluator(
                    industriesOf = { industries[it].orEmpty() },
                    superclassesOf = { superclasses[it].orEmpty() },
                    labelOf = { id -> labels.getOrPut(id) { snapshot.labelIn(id, lang) ?: "Q$id" } },
                    claimsOf = { claims[it].orEmpty() },
                )
            }
        val nodes = (industries.keys + claims.keys).sorted()
        return criteria.flatMap { criterion ->
            val textLangs = listOf(EN) + criterion.translations.keys
            nodes.flatMap { node ->
                // Facts about each company alone, whatever the scope: the app applies the scope on the chain.
                val base = evaluators.getValue(EN).findingsOn(criterion, node)
                val exported = base.map { ExportFinding(node, criterion.id, it.outcome, it.source) }
                for (lang in textLangs) {
                    val localized = criterion.localized(lang)
                    val found = evaluators.getValue(lang).findingsOn(localized, node)
                    check(found.size == base.size) { "Findings differ by language for Q$node, ${criterion.id}" }
                    found.forEachIndexed { i, f ->
                        val detail =
                            f.activities
                                .joinToString("\n") { code -> glossaryLine(code, localized.glossary[code]) }
                                .ifEmpty { f.matchedLabel }
                        exported[i].texts[lang] = f.reason to detail
                    }
                }
                exported
            }
        }
    }

    /** Main label of each kept entity, and all its labels and aliases as searchable names. */
    private fun labelsAndNames(kept: Set<Long>): Pair<Map<Long, String>, List<NameHit>> {
        log("Reading labels...")
        val best = HashMap<Long, Pair<Int, String>>()
        val names = HashMap<Pair<String, Long>, Boolean>()
        snapshot.scan("SELECT entity, lang, text, alias FROM label") { rs ->
            val id = rs.getLong(1)
            if (id !in kept) return@scan
            val lang = rs.getString(2)
            val text = rs.getString(3)
            val alias = rs.getInt(4) == 1
            val preference = LABEL_LANGS.indexOf(lang).takeIf { it >= 0 } ?: LABEL_LANGS.size
            if (!alias && preference < (best[id]?.first ?: Int.MAX_VALUE)) best[id] = preference to text
            val norm = normalizeName(text)
            if (norm.isNotEmpty()) names.merge(norm to id, alias, Boolean::and)
        }
        return best.mapValues { it.value.second } to names.map { (k, alias) -> NameHit(k.first, k.second, alias) }
    }

    /**
     * Ranks the entities sharing a name the way the resolver picks one: organization-like first
     * (by class or by description), then matched by label rather than alias, then the most connected.
     */
    private fun rank(
        names: List<NameHit>,
        orgLike: Set<Long>,
        described: Set<Long>,
        degree: Map<Long, Int>,
    ): List<Triple<String, Long, Int>> =
        names.groupBy { it.norm }.flatMap { (norm, hits) ->
            hits
                .sortedWith(
                    compareByDescending<NameHit> { it.entity in orgLike }
                        // Some schools and clubs are "organizations" too: brands and business descriptions win
                        // first (e.g. a group, not a school named after the same family).
                        .thenByDescending { it.entity in described }
                        .thenBy { it.viaAlias }
                        .thenByDescending { degree[it.entity] ?: 0 }
                        .thenBy { it.entity },
                ).mapIndexed { rank, hit -> Triple(norm, hit.entity, rank) }
        }

    @Suppress("LongParameterList")
    private fun write(
        out: Path,
        kept: Set<Long>,
        labels: Map<Long, String>,
        names: List<Triple<String, Long, Int>>,
        controllers: Map<Long, List<Long>>,
        findings: List<ExportFinding>,
    ) {
        log("Writing $out...")
        out.parent?.createDirectories()
        out.deleteIfExists()
        val builtAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
        DriverManager.getConnection("jdbc:sqlite:$out").use { db ->
            db.createStatement().use { st -> AppDatabase.CREATE.forEach(st::execute) }
            db.autoCommit = false
            insert(db, AppDatabase.META, 2, meta(builtAt).toList()) { (k, v) -> listOf(k, v) }
            insert(db, AppDatabase.ENTITY, 2, kept.sorted()) { listOf(it, labels[it] ?: "Q$it") }
            insert(db, AppDatabase.NAME, 3, names) { (norm, id, rank) -> listOf(norm, id, rank) }
            insert(db, AppDatabase.CONTROLLER, 2, controllers.flatMap { (e, cs) -> cs.map { e to it } }) {
                listOf(it.first, it.second)
            }
            insert(db, AppDatabase.CRITERION, 5, criteria.withIndex().toList()) { (i, c) ->
                listOf(c.id, i, c.scope.dbName, c.databases.joinToString(" ").ifEmpty { null }, if (c.optIn) 1 else 0)
            }
            val criterionTexts =
                criteria.flatMap { c ->
                    (listOf(EN) + c.translations.keys).map { lang -> lang to c.localized(lang) }
                }
            insert(
                db,
                AppDatabase.CRITERION_TEXT,
                columns = 6,
                criterionTexts,
            ) { (lang, c) -> listOf(c.id, lang, c.name, c.note, c.checked, c.description) }
            writeProductRules(db)
            val numbered = findings.withIndex().toList()
            insert(db, AppDatabase.FINDING, 5, numbered) { (i, f) ->
                val outcome = if (f.outcome == Outcome.NEGATIVE) AppDatabase.NEGATIVE else AppDatabase.POSITIVE
                listOf(i, f.entity, f.criterion, outcome, f.source)
            }
            val texts = numbered.flatMap { (i, f) -> f.texts.map { (lang, t) -> listOf(i, lang, t.first, t.second) } }
            insert(db, AppDatabase.FINDING_TEXT, 4, texts) { it }
            db.commit()
            db.autoCommit = true
            db.createStatement().use { it.execute("VACUUM") }
        }
        // Read by the app to know when its installed copy is out of date, without opening the database.
        out.resolveSibling("${out.fileName}.version").writeText(builtAt + "\n")
    }

    /** Product rules, judged by the app on the scanned product; reasons in every language of the criterion. */
    private fun writeProductRules(db: Connection) {
        val rules =
            criteria.flatMap { c ->
                c.rules
                    .withIndex()
                    .filter { it.value.match == Match.PRODUCT }
                    .map { (i, r) -> Triple(c, i, r) }
            }
        val numbered = rules.withIndex().toList()
        insert(db, AppDatabase.PRODUCT_RULE, 5, numbered) { (id, rule) ->
            val (c, _, r) = rule
            val outcome = if (r.outcome == Outcome.NEGATIVE) AppDatabase.NEGATIVE else AppDatabase.POSITIVE
            listOf(id, c.id, r.field, r.values.joinToString(" "), outcome)
        }
        val texts =
            numbered.flatMap { (id, rule) ->
                val (c, i, _) = rule
                (listOf(EN) + c.translations.keys).map { lang -> listOf(id, lang, c.localized(lang).rules[i].reason) }
            }
        insert(db, AppDatabase.PRODUCT_RULE_TEXT, 3, texts) { it }
    }

    /** "(e) services to settlements" for letter codes (as the UN report cites them), the bare text otherwise. */
    private fun glossaryLine(
        code: String,
        text: String?,
    ): String =
        when {
            text == null -> code
            code.length == 1 -> "($code) $text"
            else -> text
        }

    private fun meta(builtAt: String) =
        mapOf(
            AppDatabase.Meta.SCHEMA_VERSION to AppDatabase.SCHEMA_VERSION.toString(),
            AppDatabase.Meta.BUILT_AT to builtAt,
            AppDatabase.Meta.TERRITORY to territory.name,
            AppDatabase.Meta.LICENSE to "CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/)",
            AppDatabase.Meta.SOURCES to
                "Wikidata (CC0); Ethic Ally data/ (CC BY-SA 4.0), including the UN OHCHR database of business " +
                "enterprises as transcribed on English Wikipedia (CC BY-SA 4.0); references to exclusions by " +
                "Norges Bank Investment Management (source: NBIM; not licensed, see " +
                "data/claims/exclusions/README.md); hand-picked samples of the Leaping Bunny approved brands " +
                "(Cruelty Free International) and of PETA's cruelty-free list (not licensed, see " +
                "data/claims/cruelty-free/README.md)",
        )

    private fun <T> insert(
        db: Connection,
        table: String,
        columns: Int,
        rows: List<T>,
        values: (T) -> List<Any?>,
    ) {
        val placeholders = List(columns) { "?" }.joinToString()
        db.prepareStatement("INSERT INTO $table VALUES ($placeholders)").use { ps ->
            rows.forEachIndexed { n, row ->
                values(row).forEachIndexed { i, v -> ps.setObject(i + 1, v) }
                ps.addBatch()
                if ((n + 1) % BATCH == 0) ps.executeBatch()
            }
            ps.executeBatch()
        }
    }
}
