package org.chifinanzi.importer

import org.chifinanzi.importer.ownership.Resolution

object CoverageReport {
    fun summary(results: List<Pair<SeedBrand, Resolution>>): String =
        buildString {
            appendLine("| Categoria | Marchi | Trovati | Con proprietario | Profondità media |")
            appendLine("|---|---|---|---|---|")
            val groups = results.groupBy { it.first.category } + ("TOTALE" to results)
            for ((category, rows) in groups) {
                val found = rows.count { it.second.qid != null }
                val owned = rows.count { it.second.edges.isNotEmpty() }
                val avgDepth = rows.filter { it.second.edges.isNotEmpty() }.map { it.second.depth }.average()
                appendLine(
                    "| $category | ${rows.size} | ${pct(found, rows.size)} | ${pct(owned, rows.size)} | " +
                        (if (avgDepth.isNaN()) "-" else "%.1f".format(avgDepth)) + " |",
                )
            }
        }

    fun markdown(results: List<Pair<SeedBrand, Resolution>>): String =
        buildString {
            appendLine("# Copertura Wikidata: proprietà dei marchi\n")
            append(summary(results))
            appendLine("\n## Dettaglio\n")
            appendLine("| Categoria | Marchio | Entità scelta | Proprietari finali | Livelli | Archi |")
            appendLine("|---|---|---|---|---|---|")
            for ((brand, r) in results) {
                val entity =
                    r.qid?.let { "[${r.label}](https://www.wikidata.org/wiki/$it) — ${r.description ?: ""}" }
                        ?: "**non trovato**"
                val edges =
                    r.edges.joinToString("<br>") { e ->
                        val share = e.share?.let { " ${"%.0f".format(it * 100)}%" } ?: ""
                        val scope = if (e.inTerritory) "" else " _(fuori territorio: ${e.places.joinToString()})_"
                        "${e.from} →${e.property}$share→ ${e.toLabel}$scope"
                    }
                appendLine(
                    "| ${brand.category} | ${brand.name} | $entity | ${r.ultimateOwners.joinToString("<br>")} | " +
                        "${r.depth} | $edges |",
                )
            }
        }

    private fun pct(
        n: Int,
        total: Int,
    ) = "$n (${if (total == 0) 0 else n * 100 / total}%)"
}
