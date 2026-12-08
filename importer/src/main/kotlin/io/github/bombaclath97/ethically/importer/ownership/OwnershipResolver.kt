// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.ownership

import io.github.bombaclath97.ethically.importer.wikidata.SnapshotDb
import io.github.bombaclath97.ethically.importer.wikidata.normalize
import kotlinx.serialization.Serializable

@Serializable
data class OwnershipEdge(
    val from: String,
    val to: String,
    val toLabel: String,
    val property: String,
    val share: Double? = null,
    val controlling: Boolean,
    /** False when the statement is limited to places outside the territory (e.g. "applies to part: USA"). */
    val inTerritory: Boolean = true,
    /** Places the statement is limited to, as QIDs ("Q30"); empty means everywhere. */
    val places: List<String> = emptyList(),
)

@Serializable
data class Resolution(
    val query: String,
    val qid: String?,
    val label: String? = null,
    val description: String? = null,
    val edges: List<OwnershipEdge> = emptyList(),
    val ultimateOwners: List<String> = emptyList(),
    val depth: Int = 0,
    val candidates: Int = 0,
    /** The brand and every company controlling it, nearest first (QIDs). Criteria are evaluated on these. */
    val chain: List<String> = emptyList(),
)

private data class Candidate(
    val id: Long,
    val viaAlias: Boolean,
    val isOrg: Boolean,
    val degree: Int,
    val businessDescription: Boolean,
)

/**
 * Fallback when Wikidata classes are odd: the description says it is a company or a brand.
 * Italian and English words, because descriptions are read in both.
 */
internal val BUSINESS_WORDS =
    Regex(
        """\b(azienda|impresa|società|marchio|marca|multinazionale|gruppo|company|brand|corporation|""" +
            """manufacturer|retailer|label|conglomerate|holding)\b""",
        RegexOption.IGNORE_CASE,
    )

/** Resolves brand -> ownership chain from the local Wikidata snapshot. Data fixes go upstream, to Wikidata. */
class OwnershipResolver(
    private val db: SnapshotDb,
    private val territory: Territory = Territory.ITALY,
    private val maxDepth: Int = 6,
    private val maxNodes: Int = 30,
) {
    fun resolve(
        name: String,
        hint: String? = null,
    ): Resolution {
        val candidates = candidates(name)
        val chosen = choose(candidates, hint) ?: return Resolution(query = name, qid = null)
        val start = chosen.id
        val edges = mutableListOf<OwnershipEdge>()
        val depthOf = mutableMapOf(start to 0)
        val queue = ArrayDeque(listOf(start))

        while (queue.isNotEmpty() && depthOf.size < maxNodes) {
            val node = queue.removeFirst()
            val depth = depthOf.getValue(node)
            if (depth >= maxDepth) continue
            for (edge in directOwners(node)) {
                edges += edge
                val owner = edge.to.removePrefix("Q").toLong()
                if (edge.controlling && owner !in depthOf) {
                    depthOf[owner] = depth + 1
                    queue += owner
                }
            }
        }

        val hasController = edges.filter { it.controlling }.map { it.from }.toSet()
        val ultimate =
            depthOf.keys
                .filter { it != start && "Q$it" !in hasController }
                .map { "${db.label(it)} (Q$it)" }

        return Resolution(
            query = name,
            qid = "Q$start",
            label = db.label(start),
            description = db.description(start),
            edges = edges.distinct(),
            ultimateOwners = ultimate,
            depth = depthOf.values.maxOrNull() ?: 0,
            candidates = candidates.size,
            chain = depthOf.keys.map { "Q$it" },
        )
    }

    /** Owners of [id], each marked as controlling or not by [classifyControl]. */
    private fun directOwners(id: Long): List<OwnershipEdge> =
        classifyControl(db.edgesOf(id), territory, db.isCompany(id)).map { (e, controlling, inTerritory) ->
            OwnershipEdge(
                from = "Q${e.owned}",
                to = "Q${e.owner}",
                toLabel = db.label(e.owner),
                property = e.property,
                share = e.share,
                controlling = controlling,
                inTerritory = inTerritory,
                places = e.places.sorted().map { "Q$it" },
            )
        }

    /** All entities whose (normalized) label or alias matches [name] exactly. */
    private fun candidates(name: String): List<Candidate> =
        db.query(
            """
            SELECT l.entity,
                   MIN(l.alias) AS alias,
                   EXISTS (SELECT 1 FROM class c WHERE c.entity = l.entity AND (
                     c.class IN (SELECT class FROM org_class) OR c.class IN (SELECT class FROM brand_class))) AS org,
                   (SELECT COUNT(*) FROM edge WHERE owned = l.entity) +
                   (SELECT COUNT(*) FROM edge WHERE owner = l.entity) AS degree
            FROM label l WHERE l.norm = ?
            GROUP BY l.entity
            """.trimIndent(),
            normalize(name),
        ) {
            val id = it.getLong(1)
            Candidate(id, it.getInt(2) == 1, it.getInt(3) == 1, it.getInt(4), looksLikeBusiness(id))
        }

    private fun looksLikeBusiness(id: Long): Boolean = BUSINESS_WORDS.containsMatchIn(db.description(id).orEmpty())

    /**
     * Picks the most plausible candidate: one whose description or owners mention [hint] if given,
     * then organization-like, then matched by label rather than alias, then the most connected.
     */
    private fun choose(
        candidates: List<Candidate>,
        hint: String?,
    ): Candidate? {
        val pool = candidates.filter { it.isOrg || it.businessDescription || it.degree > 0 }.ifEmpty { return null }
        val hinted = hint?.let { h -> pool.filter { mentions(it.id, h) } }.orEmpty()
        return hinted
            .ifEmpty { pool }
            .sortedWith(
                compareByDescending<Candidate> { it.isOrg || it.businessDescription }
                    .thenBy { it.viaAlias }
                    .thenByDescending { it.degree },
            ).first()
    }

    private fun mentions(
        id: Long,
        hint: String,
    ): Boolean {
        val needle = normalize(hint)
        if (db.descriptions(id).any { normalize(it).contains(needle) }) return true
        return db.edgesOf(id).any { normalize(db.label(it.owner)).contains(needle) }
    }
}
