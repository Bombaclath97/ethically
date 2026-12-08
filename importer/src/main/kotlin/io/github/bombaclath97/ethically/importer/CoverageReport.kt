// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer

import io.github.bombaclath97.ethically.importer.criteria.Criterion
import io.github.bombaclath97.ethically.importer.criteria.Outcome
import io.github.bombaclath97.ethically.importer.criteria.Verdict
import io.github.bombaclath97.ethically.importer.ownership.Resolution

object CoverageReport {
    fun summary(results: List<Pair<SeedBrand, Resolution>>): String =
        buildString {
            appendLine("| Category | Brands | Found | With owner | Mean depth |")
            appendLine("|---|---|---|---|---|")
            val groups = results.groupBy { it.first.category } + ("TOTAL" to results)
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
            appendLine("# Wikidata coverage: brand ownership\n")
            append(summary(results))
            appendLine("\n## Details\n")
            appendLine("| Category | Brand | Chosen item | Ultimate owners | Levels | Edges |")
            appendLine("|---|---|---|---|---|---|")
            for ((brand, r) in results) {
                val entity =
                    r.qid?.let { "[${r.label}](https://www.wikidata.org/wiki/$it) — ${r.description ?: ""}" }
                        ?: "**not found**"
                val edges =
                    r.edges.joinToString("<br>") { e ->
                        val share = e.share?.let { " ${"%.0f".format(it * 100)}%" } ?: ""
                        val scope = if (e.inTerritory) "" else " _(out of territory: ${e.places.joinToString()})_"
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
            appendLine("\n## Criteria\n")
            for (c in criteria) {
                val hits =
                    verdicts.mapNotNull { (brand, vs) ->
                        vs.firstOrNull { it.criterion == c.id && it.outcome == Outcome.NEGATIVE }?.let { brand to it }
                    }
                appendLine("### ${c.name}: ${hits.size} brands out of ${verdicts.size}\n")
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
