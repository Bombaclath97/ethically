// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.claims

/** One row of the OHCHR list as transcribed on Wikipedia. */
data class OhchrRow(
    val number: Int,
    /** The enterprise name as displayed (link text). */
    val name: String,
    /** English Wikipedia article linked from the name, if any. */
    val enwikiTitle: String?,
    /** Hebrew Wikipedia article, from {{ill|Name|he|Title}}, if any. */
    val hewikiTitle: String?,
    /** Wikidata QID given directly by the source, from {{ill|Name|qid=Q123}}, if any. */
    val qid: String? = null,
    val activities: List<String>,
    val homeState: String,
    /** From the 2026 edition on: "Contribution" or "Direct linkage" (adverse impact on self-determination). */
    val involvement: String? = null,
)

private val LINK = Regex("""\[\[([^|\]]+)(?:\|([^\]]+))?]]""")
private val ILL_QID = Regex("""\{\{ill\|([^|}]+)\|[^}]*?qid=(Q\d+)[^}]*}}""")
private val ILL = Regex("""\{\{ill\|([^|}]+)\|([a-z-]+)\|([^|}]+)[^}]*}}""")
private val CODE = Regex("""\(([a-j])\)""")
private const val CELLS_PER_ROW = 4

/**
 * Parses the `wikitable` following [sectionMarker] in the wikitext of
 * "List of companies operating in West Bank settlements": columns No. | Business enterprise |
 * Listed activity | Home state. Rows are separated by `|-`, cells start with `|`.
 */
object WikiTable {
    fun parse(
        wikitext: String,
        sectionMarker: String,
    ): List<OhchrRow> {
        val start = wikitext.indexOf(sectionMarker)
        require(start >= 0) { "Section \"$sectionMarker\" not found" }
        val tableStart = wikitext.indexOf("{|", start)
        val tableEnd = wikitext.indexOf("\n|}", tableStart)
        require(tableStart >= 0 && tableEnd > tableStart) { "Table not found after \"$sectionMarker\"" }
        return wikitext
            .substring(tableStart, tableEnd)
            .split("\n|-")
            .drop(1) // header
            .mapNotNull(::parseRow)
    }

    private fun parseRow(block: String): OhchrRow? {
        val cells =
            block
                .lines()
                .map { it.trim() }
                .filter { it.startsWith("|") && !it.startsWith("|-") && !it.startsWith("|}") }
                .map { it.removePrefix("|").trim() }
        val number = cells.firstOrNull()?.toIntOrNull()
        return if (cells.size < CELLS_PER_ROW || number == null) {
            null
        } else {
            toRow(number, cells[1], cells[2], cells[3]).copy(
                involvement =
                    cells.getOrNull(CELLS_PER_ROW)?.takeIf {
                        it.isNotBlank()
                    },
            )
        }
    }

    private fun toRow(
        number: Int,
        nameCell: String,
        activityCell: String,
        state: String,
    ): OhchrRow {
        val illQid = ILL_QID.find(nameCell)
        val ill = ILL.find(nameCell)
        val link = LINK.find(nameCell)
        val name =
            when {
                illQid != null -> illQid.groupValues[1]
                ill != null -> ill.groupValues[1]
                link != null -> link.groupValues[2].ifEmpty { link.groupValues[1] }
                else -> nameCell
            }.trim()
        return OhchrRow(
            number = number,
            name = name,
            enwikiTitle = link?.groupValues?.get(1)?.trim(),
            hewikiTitle =
                ill
                    ?.takeIf { it.groupValues[2] == "he" }
                    ?.groupValues
                    ?.get(3)
                    ?.trim(),
            activities = CODE.findAll(activityCell).map { it.groupValues[1] }.toList(),
            homeState = stripMarkup(state),
            qid = illQid?.groupValues?.get(2),
        )
    }

    private fun stripMarkup(text: String): String =
        LINK
            .replace(text) {
                it.groupValues[2].ifEmpty { it.groupValues[1] }
            }.trim()
}
