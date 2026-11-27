package org.chifinanzi.importer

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
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.chifinanzi.importer.criteria.CriterionLoader
import org.chifinanzi.importer.criteria.Evaluator
import org.chifinanzi.importer.criteria.Outcome
import org.chifinanzi.importer.criteria.Verdict
import org.chifinanzi.importer.ownership.OwnershipResolver
import org.chifinanzi.importer.ownership.Resolution
import org.chifinanzi.importer.products.Barcode
import org.chifinanzi.importer.products.BrandPicker
import org.chifinanzi.importer.products.Product
import org.chifinanzi.importer.products.ProductClient
import org.chifinanzi.importer.wikidata.Snapshot
import org.chifinanzi.importer.wikidata.SnapshotDb
import org.chifinanzi.importer.wikidata.defaultCacheDir
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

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
    private val cache by option(help = "Cache directory (default: \$CHIFINANZI_CACHE or ~/tmp/chifinanzi-cache)")
        .path()
        .default(defaultCacheDir())
    private val refresh by option(help = "Re-download the TSV files even if cached").flag()

    override fun run() {
        val snapshot = Snapshot(cache, ::echo)
        echo("Download da QLever...")
        snapshot.download(refresh)
        echo("Costruzione SQLite...")
        snapshot.build()
    }
}

class WikidataCoverage : CliktCommand(name = "wikidata-coverage") {
    private val brands by option(help = "YAML list of brands")
        .path(mustExist = true)
        .default(Path("data/seed/brands-it.yaml"))
    private val out by option(help = "Output directory").path().default(Path("reports"))
    private val cache by option(help = "Cache directory").path().default(defaultCacheDir())
    private val limit by option(help = "Process only the first N brands").int()
    private val criteriaDir by option("--criteria", help = "Criteria directory")
        .path()
        .default(Path("data/criteria"))

    override fun run() {
        val db = Snapshot(cache, ::echo).dbPath
        if (!db.exists()) {
            echo("Snapshot mancante: lancia prima `wikidata-snapshot`.", err = true)
            return
        }
        val seed =
            Yaml.default
                .decodeFromString(ListSerializer(SeedBrand.serializer()), brands.readText())
                .let { all -> limit?.let { all.take(it) } ?: all }
        val criteria = CriterionLoader.load(criteriaDir)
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
                                r.qid == null -> "NON TROVATO"
                                r.ultimateOwners.isEmpty() -> "nessun proprietario (${r.label}: ${r.description})"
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

/** Explains, for one brand, who controls it and which criteria fire, with the facts behind them. */
class VerdictCommand : CliktCommand(name = "verdict") {
    private val brand by argument(help = "Brand name, e.g. \"Nutella\" (or use --barcode)").optional()
    private val barcode by option(help = "Product barcode (EAN/UPC), looked up on Open Food/Beauty/Products Facts")
    private val hint by option(help = "Text expected in the Wikidata description, to disambiguate")
    private val cache by option(help = "Cache directory").path().default(defaultCacheDir())
    private val criteriaDir by option("--criteria", help = "Criteria directory")
        .path()
        .default(Path("data/criteria"))

    override fun run() {
        val db = Snapshot(cache, ::echo).dbPath
        if (!db.exists()) {
            echo("Snapshot mancante: lancia prima `wikidata-snapshot`.", err = true)
            return
        }
        SnapshotDb(db).use { snapshot ->
            val resolver = OwnershipResolver(snapshot)
            val r =
                (barcode?.let { resolveBarcode(it, resolver) } ?: brand?.let { resolveBrand(it, resolver) }) ?: return
            echo("${r.label} (${r.qid}) — ${r.description.orEmpty()}")
            echo("Catena di controllo: " + r.chain.joinToString(" → ") { "${snapshot.label(numericQid(it))} ($it)" })
            printCriteria(evaluatorFor(snapshot), r)
        }
    }

    private fun resolveBrand(
        name: String,
        resolver: OwnershipResolver,
    ): Resolution? =
        resolver.resolve(name, hint).takeIf { it.qid != null }
            ?: null.also { echo("$name: non trovato su Wikidata.") }

    private fun resolveBarcode(
        code: String,
        resolver: OwnershipResolver,
    ): Resolution? {
        val product = findProduct(code) ?: return null
        echo("Prodotto: ${product.name ?: "(senza nome)"} — ${product.url}")
        echo("Marchi indicati: ${product.brands.ifEmpty { listOf("nessuno") }.joinToString()}")
        val picked = BrandPicker.pick(product) { resolver.resolve(it, hint) }
        if (picked == null) {
            echo("Nessuno dei marchi è su Wikidata: " + BrandPicker.guesses(product).joinToString { it.name })
        } else {
            val how = if (picked.guess.inferred) " (dedotto dal nome del prodotto)" else ""
            echo("Marchio usato: ${picked.guess.name}$how\n")
        }
        return picked?.resolution
    }

    private fun findProduct(code: String): Product? =
        if (!Barcode.isValid(code)) {
            null.also { echo("$code non è un barcode valido (cifra di controllo errata?).", err = true) }
        } else {
            ProductClient(cache).lookup(code)
                ?: null.also {
                    echo(
                        "$code: non trovato su Open Food Facts / Open Beauty Facts / Open Products Facts.",
                    )
                }
        }

    private fun printCriteria(
        evaluator: Evaluator,
        r: Resolution,
    ) {
        for (criterion in CriterionLoader.load(criteriaDir)) {
            val v = evaluator.evaluate(criterion, r.chain.map(::numericQid))
            val light =
                when (v.outcome) {
                    Outcome.NEGATIVE -> "🔴"
                    Outcome.POSITIVE -> "🟢"
                    null -> "⚪ nessun dato"
                }
            echo("\n${criterion.name}: $light")
            v.findings.forEach { f ->
                echo("  perché: ${f.entityLabel} (${f.entity}) — ${f.reason}: ${f.matchedLabel}")
                echo("  fonte:  ${f.source}")
            }
        }
    }
}

private fun numericQid(qid: String): Long = qid.removePrefix("Q").toLong()

private fun evaluatorFor(snapshot: SnapshotDb): Evaluator {
    val superclasses = snapshot.industrySuperclasses()
    return Evaluator(snapshot::industriesOf, { superclasses[it].orEmpty() }, snapshot::label)
}

fun main(args: Array<String>) = Root().subcommands(WikidataSnapshot(), WikidataCoverage(), VerdictCommand()).main(args)
