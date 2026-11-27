package org.chifinanzi.importer

import org.chifinanzi.importer.criteria.Criterion
import org.chifinanzi.importer.criteria.Outcome
import org.chifinanzi.importer.criteria.Verdict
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

    /** Per criterion: how many brands it fires on, and why. */
    fun criteria(
        criteria: List<Criterion>,
        verdicts: Map<String, List<Verdict>>,
    ): String =
        buildString {
            appendLine("\n## Criteri\n")
            for (c in criteria) {
                val hits =
                    verdicts.mapNotNull { (brand, vs) ->
                        vs.firstOrNull { it.criterion == c.id && it.outcome == Outcome.NEGATIVE }?.let { brand to it }
                    }
                appendLine("### ${c.name}: ${hits.size} marchi su ${verdicts.size}\n")
                for ((brand, v) in hits) {
                    val why = v.findings.joinToString("; ") { "${it.entityLabel}: ${it.matchedLabel}" }
                    appendLine("- **$brand**: $why")
                }
                appendLine()
            }
        }

    private fun pct(
        n: Int,
        total: Int,
    ) = "$n (${if (total == 0) 0 else n * 100 / total}%)"
}
