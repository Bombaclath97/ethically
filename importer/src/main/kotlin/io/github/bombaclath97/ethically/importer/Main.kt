// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer

import com.charleskorn.kaml.Yaml
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.clikt.parameters.types.path
import io.github.bombaclath97.ethically.core.AppDatabase
import io.github.bombaclath97.ethically.core.lightOf
import io.github.bombaclath97.ethically.core.products.Barcode
import io.github.bombaclath97.ethically.core.products.BrandPicker
import io.github.bombaclath97.ethically.core.products.Product
import io.github.bombaclath97.ethically.core.products.ProductRule
import io.github.bombaclath97.ethically.core.products.matchProductRules
import io.github.bombaclath97.ethically.importer.appdb.AppDbExport
import io.github.bombaclath97.ethically.importer.claims.ClaimLoader
import io.github.bombaclath97.ethically.importer.claims.DEFAULT_OHCHR_EDITION
import io.github.bombaclath97.ethically.importer.claims.OHCHR_EDITIONS
import io.github.bombaclath97.ethically.importer.claims.OhchrEdition
import io.github.bombaclath97.ethically.importer.claims.OhchrImport
import io.github.bombaclath97.ethically.importer.claims.SubjectMatch
import io.github.bombaclath97.ethically.importer.claims.claimListSerializer
import io.github.bombaclath97.ethically.importer.criteria.Criterion
import io.github.bombaclath97.ethically.importer.criteria.CriterionLoader
import io.github.bombaclath97.ethically.importer.criteria.Evaluator
import io.github.bombaclath97.ethically.importer.criteria.Finding
import io.github.bombaclath97.ethically.importer.criteria.Outcome
import io.github.bombaclath97.ethically.importer.criteria.Scope
import io.github.bombaclath97.ethically.importer.criteria.Verdict
import io.github.bombaclath97.ethically.importer.ownership.OwnershipResolver
import io.github.bombaclath97.ethically.importer.ownership.Resolution
import io.github.bombaclath97.ethically.importer.products.ProductClient
import io.github.bombaclath97.ethically.importer.wikidata.Snapshot
import io.github.bombaclath97.ethically.importer.wikidata.SnapshotDb
import io.github.bombaclath97.ethically.importer.wikidata.defaultCacheDir
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.readText
import kotlin.io.path.writeText
import io.github.bombaclath97.ethically.core.Outcome as CoreOutcome

private const val MISSING_SNAPSHOT = "Snapshot missing: run `wikidata-snapshot` first."
private val DEFAULT_CRITERIA = Path("data/criteria")
private val DEFAULT_CLAIMS = Path("data/claims")

@Serializable
data class SeedBrand(
    val name: String,
    val category: String,
    val hint: String? = null,
)

private val prettyJson =
    Json {
        prettyPrint = true
        encodeDefaults = true
    }

class Root : CliktCommand(name = "importer") {
    override fun run() = Unit
}

class WikidataSnapshot : CliktCommand(name = "wikidata-snapshot") {
    private val cache by option(help = "Cache directory (default: \$ETHICALLY_CACHE or ~/tmp/ethically-cache)")
        .path()
        .default(defaultCacheDir())
    private val refresh by option(help = "Re-download the TSV files even if cached").flag()

    override fun run() {
        val snapshot = Snapshot(cache, ::echo)
        echo("Downloading from QLever...")
        snapshot.download(refresh)
        echo("Building SQLite...")
        snapshot.build()
        echo("Filling missing names...")
        snapshot.fillMissingLabels(refresh)
    }
}

class WikidataCoverage : CliktCommand(name = "wikidata-coverage") {
    private val brands by option(help = "YAML list of brands")
        .path(mustExist = true)
        .default(Path("data/seed/brands-it.yaml"))
    private val out by option(help = "Output directory").path().default(Path("reports"))
    private val cache by option(help = "Cache directory").path().default(defaultCacheDir())
    private val limit by option(help = "Process only the first N brands").int()
    private val criteriaDir by option("--criteria", help = "Criteria directory").path().default(DEFAULT_CRITERIA)
    private val lang by option(help = "Language for criteria texts (e.g. en, it)").default("en")

    override fun run() {
        val db = Snapshot(cache, ::echo).dbPath
        if (!db.exists()) return echo(MISSING_SNAPSHOT, err = true)
        val seed =
            Yaml.default
                .decodeFromString(ListSerializer(SeedBrand.serializer()), brands.readText())
                .let { all -> limit?.let { all.take(it) } ?: all }
        val criteria = CriterionLoader.load(criteriaDir).map { it.localized(lang) }
        lateinit var verdicts: Map<String, List<Verdict>>
        val results =
            SnapshotDb(db).use { snapshot ->
                val resolver = OwnershipResolver(snapshot)
                val evaluator = evaluatorFor(snapshot)
                seed
                    .mapIndexed { i, brand ->
                        val r = resolver.resolve(brand.name, brand.hint)
                        val status =
                            when {
                                r.qid == null -> "NOT FOUND"
                                r.ultimateOwners.isEmpty() -> "no owner (${r.label}: ${r.description})"
                                else -> r.ultimateOwners.joinToString()
                            }
                        echo("[${i + 1}/${seed.size}] ${brand.name}: $status")
                        brand to r
                    }.also { rs ->
                        verdicts =
                            rs.associate { (brand, r) ->
                                brand.name to criteria.map { evaluator.evaluate(it, r.chain.map(::numericQid)) }
                            }
                    }
            }
        out.createDirectories()
        out.resolve("wikidata-coverage.json").writeText(
            prettyJson.encodeToString(ListSerializer(Resolution.serializer()), results.map { it.second }),
        )
        out.resolve("wikidata-coverage.md").writeText(
            CoverageReport.markdown(results) + CoverageReport.criteria(criteria, verdicts),
        )
        echo("\n" + CoverageReport.summary(results))
        echo(CoverageReport.criteria(criteria, verdicts))
        echo("Report: ${out.resolve("wikidata-coverage.md")}")
    }
}

/**
 * Imports the OHCHR database of business enterprises involved in Israeli settlements, from its
 * Wikipedia transcription (CC BY-SA 4.0), into data/claims/occupation/ohchr-<year>.yaml.
 */
class OhchrImportCommand : CliktCommand(name = "ohchr-import") {
    private val edition by option(help = "Edition (year)").int().default(DEFAULT_OHCHR_EDITION)
    private val out by option(help = "Output directory").path().default(Path("data/claims/occupation"))
    private val cache by option(help = "Cache directory").path().default(defaultCacheDir())
    private val wikitext by option(help = "Read the article wikitext from this file instead of Wikipedia (dry run)")
        .path(mustExist = true)

    override fun run() {
        val ed =
            OHCHR_EDITIONS[edition]
                ?: return echo("Edition $edition is not configured: ${OHCHR_EDITIONS.keys}", err = true)
        val db = Snapshot(cache, ::echo).dbPath
        if (!db.exists()) return echo(MISSING_SNAPSHOT, err = true)
        val result = SnapshotDb(db).use { OhchrImport(OwnershipResolver(it)).run(ed, wikitext?.readText()) }
        out.createDirectories()
        val file = out.resolve("ohchr-$edition.yaml")
        val yaml = Yaml.default.encodeToString(claimListSerializer, result.claims)
        file.writeText(ohchrHeader(ed, result.wikipediaRevision) + yaml + "\n")
        val byMatch = result.claims.groupingBy { it.subjectMatch }.eachCount()
        echo("${result.claims.size} enterprises → $file")
        echo(
            "Linked to Wikidata: " + SubjectMatch.entries.joinToString { "${it.name.lowercase()}=${byMatch[it] ?: 0}" },
        )
        val sure = setOf(SubjectMatch.QID_IN_SOURCE, SubjectMatch.ENWIKI_LINK, SubjectMatch.HEWIKI_LINK)
        val toReview = result.claims.filter { it.subjectMatch !in sure }
        echo("\nTo review (${toReview.size}):")
        toReview.forEach {
            echo(
                "  ${it.id} [${it.subjectMatch.name.lowercase()}] ${it.subjectName} → ${it.subject ?: "?"}",
            )
        }
    }
}

private fun ohchrHeader(
    ed: OhchrEdition,
    revision: Long,
) = """
    |# UN (OHCHR) database of business enterprises involved in the listed activities in Israeli settlements
    |# in the Occupied Palestinian Territory — ${ed.year} edition, document ${ed.document} (${ed.published}).
    |#
    |# GENERATED by `importer ohchr-import --edition ${ed.year}`: do not edit by hand, regenerate.
    |# Transcription source: Wikipedia, "List of companies operating in West Bank settlements",
    |# revision $revision (https://en.wikipedia.org/w/index.php?oldid=$revision), CC BY-SA 4.0.
    |# This data is distributed under CC BY-SA 4.0 (see data/LICENSE), with the same attribution.
    |#
    |# To fix an enterprise or its Wikidata link: fix Wikipedia or Wikidata, then regenerate.
    |
    """.trimMargin()

/** Explains, for one brand, who controls it and which criteria fire, with the facts behind them. */
class VerdictCommand : CliktCommand(name = "verdict") {
    private val brand by argument(help = "Brand name, e.g. \"Spready\" (or use --barcode)").optional()
    private val barcode by option(help = "Product barcode (EAN/UPC), looked up on Open Food/Beauty/Products Facts")
    private val hint by option(help = "Text expected in the Wikidata description, to disambiguate")
    private val cache by option(help = "Cache directory").path().default(defaultCacheDir())
    private val criteriaDir by option("--criteria", help = "Criteria directory").path().default(DEFAULT_CRITERIA)
    private val lang by option(help = "Language for criteria texts (e.g. en, it)").default("en")

    override fun run() {
        val db = Snapshot(cache, ::echo).dbPath
        if (!db.exists()) return echo(MISSING_SNAPSHOT, err = true)
        val criteria = CriterionLoader.load(criteriaDir).map { it.localized(lang) }
        val (productCriteria, groupCriteria) = criteria.partition { it.scope == Scope.PRODUCT }
        val fields = productCriteria.flatMap { c -> c.rules.mapNotNull { it.field } }.toSet()
        val product = barcode?.let { findProduct(it, fields) }
        if (barcode == null || product != null) explain(db, product, productCriteria, groupCriteria)
    }

    private fun explain(
        db: Path,
        product: Product?,
        productCriteria: List<Criterion>,
        groupCriteria: List<Criterion>,
    ) {
        SnapshotDb(db).use { snapshot ->
            val resolver = OwnershipResolver(snapshot)
            product?.let { printProduct(it, productCriteria) }
            val r = (product?.let { pickBrand(it, resolver) } ?: brand?.let { resolveBrand(it, resolver) }) ?: return
            echo("${r.label} (${r.qid}) — ${r.description.orEmpty()}")
            echo("Control chain: " + r.chain.joinToString(" → ") { "${snapshot.label(numericQid(it))} ($it)" })
            printCriteria(evaluatorFor(snapshot), r, groupCriteria)
        }
    }

    /** The product criteria, judged on [product] as the app does. */
    private fun printProduct(
        product: Product,
        criteria: List<Criterion>,
    ) {
        echo("Product: ${product.name ?: "(no name)"} — ${product.url}")
        echo("Listed brands: ${product.brands.ifEmpty { listOf("none") }.joinToString()}")
        for (c in criteria.filter { it.databases.isEmpty() || product.source in it.databases }) {
            val rules =
                c.rules.mapIndexed { i, r ->
                    val outcome = if (r.outcome == Outcome.NEGATIVE) CoreOutcome.NEGATIVE else CoreOutcome.POSITIVE
                    ProductRule(i.toLong(), c.id, r.field!!, r.values.toSet(), outcome)
                }
            val matches = matchProductRules(rules, product)
            val looked = rules.any { product.facts[it.field].orEmpty().isNotEmpty() }
            val light =
                when (lightOf(matches.map { it.rule.outcome })) {
                    CoreOutcome.NEGATIVE -> "🔴"
                    CoreOutcome.POSITIVE -> "🟢"
                    null -> if (looked) "⚪ nothing found" else "⚪ no data"
                }
            echo("\n${c.name} (product): $light")
            matches.forEach { m -> echo("  why:    ${c.rules[m.rule.id.toInt()].reason}: ${m.value}") }
        }
        echo("")
    }

    private fun resolveBrand(
        name: String,
        resolver: OwnershipResolver,
    ): Resolution? =
        resolver.resolve(name, hint).takeIf { it.qid != null } ?: null.also { echo("$name: not found on Wikidata.") }

    private fun pickBrand(
        product: Product,
        resolver: OwnershipResolver,
    ): Resolution? {
        val picked =
            BrandPicker.pick(product, { it.chain.size }) { name ->
                resolver.resolve(name, hint).takeIf { it.qid != null }
            }
        if (picked == null) {
            echo("None of the brands is on Wikidata: " + BrandPicker.guesses(product).joinToString { it.name })
        } else {
            val how = if (picked.guess.inferred) " (inferred from the product name)" else ""
            echo("Brand used: ${picked.guess.name}$how\n")
        }
        return picked?.resolution
    }

    private fun findProduct(
        code: String,
        fields: Set<String>,
    ): Product? =
        if (!Barcode.isValid(code)) {
            null.also { echo("$code is not a valid barcode (wrong check digit?).", err = true) }
        } else {
            ProductClient(cache, fields).lookup(code)
                ?: null.also { echo("$code: not found on Open Food Facts / Open Beauty Facts / Open Products Facts.") }
        }

    private fun printFinding(
        f: Finding,
        criterion: Criterion,
    ) {
        echo("  why:    ${f.entityLabel} (${f.entity}) — ${f.reason}: ${f.matchedLabel}")
        f.activities.forEach { code -> criterion.glossary[code]?.let { echo("          ($code) $it") } }
        echo("  source: ${f.source}")
    }

    private fun printCriteria(
        evaluator: Evaluator,
        r: Resolution,
        criteria: List<Criterion>,
    ) {
        for (criterion in criteria) {
            val chain = r.chain.map(::numericQid)
            val v = evaluator.evaluate(criterion, chain)
            val light =
                when (v.outcome) {
                    Outcome.NEGATIVE -> "🔴"
                    Outcome.POSITIVE -> "🟢"
                    null -> if (criterion.judged(chain).isEmpty()) "⚪ no data" else "⚪ nothing found"
                }
            echo("\n${criterion.name}: $light")
            v.findings.forEach { printFinding(it, criterion) }
            if (v.findings.isNotEmpty()) criterion.note?.let { echo("  note:   $it") }
        }
    }
}

/** Builds the database the app ships with (see io.github.bombaclath97.ethically.core.AppDatabase). */
class AppDbCommand : CliktCommand(name = "app-db") {
    private val out by option(help = "Output file (gitignored; the app bundles it)")
        .path()
        .default(Path("shared/src/commonMain/composeResources/files/${AppDatabase.FILE_NAME}"))
    private val cache by option(help = "Cache directory").path().default(defaultCacheDir())
    private val criteriaDir by option("--criteria", help = "Criteria directory").path().default(DEFAULT_CRITERIA)

    override fun run() {
        val db = Snapshot(cache, ::echo).dbPath
        if (!db.exists()) return echo(MISSING_SNAPSHOT, err = true)
        val criteria = CriterionLoader.load(criteriaDir)
        val claims = ClaimLoader.bySubject(ClaimLoader.load(DEFAULT_CLAIMS))
        val stats = SnapshotDb(db).use { AppDbExport(it, criteria, claims, log = ::echo).run(out) }
        echo("$stats\n→ $out (${out.fileSize() / BYTES_PER_MB} MB)")
    }
}

private const val BYTES_PER_MB = 1_048_576

private fun numericQid(qid: String): Long = qid.removePrefix("Q").toLong()

private fun evaluatorFor(
    snapshot: SnapshotDb,
    claimsDir: Path = DEFAULT_CLAIMS,
): Evaluator {
    val superclasses = snapshot.industrySuperclasses()
    val claims = ClaimLoader.bySubject(ClaimLoader.load(claimsDir))
    return Evaluator(snapshot::industriesOf, { superclasses[it].orEmpty() }, snapshot::label, { claims[it].orEmpty() })
}

fun main(args: Array<String>) =
    Root()
        .subcommands(WikidataSnapshot(), WikidataCoverage(), VerdictCommand(), OhchrImportCommand(), AppDbCommand())
        .main(args)
