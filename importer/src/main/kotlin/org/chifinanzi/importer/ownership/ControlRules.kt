package org.chifinanzi.importer.ownership

/** Below this share an owner is a minority shareholder: recorded, not followed. */
const val CONTROL_SHARE = 0.5

/** Properties that state ownership; P176 (manufacturer) is only a fallback, see [classifyControl]. */
private val OWNERSHIP_PROPERTIES = setOf("P127", "P749", "P355", "P1716")

/** One edge owned -> owner, before deciding whether it means control. */
data class RawEdge(
    val owned: Long,
    val owner: Long,
    val property: String,
    val share: Double? = null,
)

/**
 * Decides which of the edges leaving one entity mean *control* (and are followed up the chain):
 * - an explicit share decides: >= [CONTROL_SHARE];
 * - P127 "owned by" without share is control only if it is the only P127 statement
 *   (listed companies often have several institutional shareholders without shares);
 * - P176 "manufacturer" is control only when there is no ownership edge at all
 *   (otherwise it is usually a licensed bottler or co-packer, e.g. Pepsi bottled by Mattoni);
 * - P749 parent, P355 subsidiary-of, P1716 brand-of are control.
 */
fun classifyControl(edges: List<RawEdge>): List<Pair<RawEdge, Boolean>> {
    val soleOwnedBy = edges.count { it.property == "P127" } == 1
    val hasOwnership = edges.any { it.property in OWNERSHIP_PROPERTIES }
    return edges.map { edge ->
        val controlling =
            when {
                edge.share != null -> edge.share >= CONTROL_SHARE
                edge.property == "P127" -> soleOwnedBy
                edge.property == "P176" -> !hasOwnership
                else -> true
            }
        edge to controlling
    }
}

/**
 * Wikidata's P1107 "proportion" should be 0..1, but many statements use percent (28.7 for 28.7%).
 * Values in (1, 100] are read as percent; anything else out of range is dropped as invalid.
 */
fun normalizeShare(raw: Double?): Double? =
    when {
        raw == null -> null
        raw in 0.0..1.0 -> raw
        raw > 1.0 && raw <= 100.0 -> raw / 100.0
        else -> null
    }
