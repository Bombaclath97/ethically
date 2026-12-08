// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.ownership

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
    /**
     * Places the statement is limited to (qualifiers P518 "applies to part", P276, P3005, P1001),
     * as numeric QIDs. Empty means "everywhere".
     */
    val places: Set<Long> = emptySet(),
)

/**
 * Where the user shops. A statement limited to other places (e.g. a brand owned by a different company
 * "applies to part: United States, Canada") does not apply there.
 */
data class Territory(
    val name: String,
    /** The country and the areas that contain it, as numeric QIDs. */
    val places: Set<Long>,
) {
    fun covers(edge: RawEdge): Boolean = edge.places.isEmpty() || edge.places.any { it in places }

    companion object {
        /** Italy (Q38), Europe (Q46), European Union (Q458), Southern Europe (Q27449), Earth (Q2), world (Q16502). */
        val ITALY = Territory("Italia", setOf(38L, 46L, 458L, 27449L, 2L, 16502L))
    }
}

data class ClassifiedEdge(
    val edge: RawEdge,
    /** Followed up the chain. */
    val controlling: Boolean,
    /** False when the statement is limited to places outside the [Territory]: shown, never followed. */
    val inTerritory: Boolean,
)

/**
 * Decides which of the edges leaving one entity mean *control* (and are followed up the chain).
 * Edges limited to places outside [territory] are kept for display but never control, and do not
 * count in the rules below. Among the others:
 * - an explicit share decides: >= [CONTROL_SHARE];
 * - P127 "owned by" without share is control only if it is the only P127 statement
 *   (listed companies often have several institutional shareholders without shares);
 * - P176 "manufacturer" is control only when there is no ownership edge at all
 *   (otherwise it is usually a licensed bottler or co-packer, e.g. a soft drink bottled under licence abroad);
 * - P1716 brand-of is control only when the owned item is a brand, not a company ([ownedIsCompany]):
 *   retailers and licensees also list the brands they carry;
 * - P749 parent and P355 subsidiary-of are control.
 */
fun classifyControl(
    edges: List<RawEdge>,
    territory: Territory = Territory.ITALY,
    ownedIsCompany: Boolean = false,
): List<ClassifiedEdge> {
    val local = edges.filter(territory::covers)
    val soleOwnedBy = local.count { it.property == "P127" } == 1
    val hasOwnership = local.any { it.property in OWNERSHIP_PROPERTIES }
    return edges.map { edge ->
        val inTerritory = territory.covers(edge)
        val controlling =
            inTerritory &&
                when {
                    edge.share != null -> edge.share >= CONTROL_SHARE
                    edge.property == "P127" -> soleOwnedBy
                    edge.property == "P176" -> !hasOwnership
                    // "X has brand Y" also comes from retailers and licensees (a fuel distributor listing an oil
                    // company, a single store listing its chain): it means ownership only for pure brands.
                    edge.property == "P1716" -> !ownedIsCompany
                    else -> true
                }
        ClassifiedEdge(edge, controlling, inTerritory)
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
