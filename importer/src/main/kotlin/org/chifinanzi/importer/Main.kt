package org.chifinanzi.importer

import com.charleskorn.kaml.Yaml
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.clikt.parameters.types.path
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.chifinanzi.importer.ownership.OwnershipResolver
import org.chifinanzi.importer.ownership.Resolution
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
        val results =
            SnapshotDb(db).use { snapshot ->
                val resolver = OwnershipResolver(snapshot)
                seed.mapIndexed { i, brand ->
                    val r = resolver.resolve(brand.name, brand.hint)
                    val status =
                        when {
                            r.qid == null -> "NON TROVATO"
                            r.ultimateOwners.isEmpty() -> "nessun proprietario (${r.label}: ${r.description})"
                            else -> r.ultimateOwners.joinToString()
                        }
                    echo("[${i + 1}/${seed.size}] ${brand.name}: $status")
                    brand to r
                }
            }
        out.createDirectories()
        out.resolve("wikidata-coverage.json").writeText(
            prettyJson.encodeToString(ListSerializer(Resolution.serializer()), results.map { it.second }),
        )
        out.resolve("wikidata-coverage.md").writeText(CoverageReport.markdown(results))
        echo("\n" + CoverageReport.summary(results))
        echo("Report: ${out.resolve("wikidata-coverage.md")}")
    }
}

fun main(args: Array<String>) = Root().subcommands(WikidataSnapshot(), WikidataCoverage()).main(args)
