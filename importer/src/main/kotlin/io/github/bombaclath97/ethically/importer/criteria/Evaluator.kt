// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.criteria

import io.github.bombaclath97.ethically.importer.claims.Claim
import kotlinx.serialization.Serializable

/** One fact that made a criterion fire, with where it comes from. */
@Serializable
data class Finding(
    val criterion: String,
    val outcome: Outcome,
    /** The company in the control chain the fact is about (the brand itself or one of its controllers). */
    val entity: String,
    val entityLabel: String,
    /** The matched value, e.g. the industry QID, and the rule value it falls under. */
    val matched: String,
    val matchedLabel: String,
    val reason: String,
    /** Where to check the fact: the Wikidata item holding the statement, or the claim's first source. */
    val source: String,
    /** Codes from the fact (e.g. OHCHR activities), explained by the criterion's glossary. */
    val activities: List<String> = emptyList(),
)

@Serializable
data class Verdict(
    val criterion: String,
    val outcome: Outcome?,
    val findings: List<Finding>,
)

/**
 * Evaluates criteria along a control chain (the brand and every company that controls it).
 * Propagation is "down": a fact about a controlling company applies to all the brands it controls,
 * because buying the brand finances the group. A criterion's [Scope] can narrow that to the brand
 * alone or to its owners alone.
 *
 * Data access is passed in as functions so the logic can be tested without a snapshot.
 */
class Evaluator(
    private val industriesOf: (Long) -> Set<Long>,
    private val superclassesOf: (Long) -> Set<Long>,
    private val labelOf: (Long) -> String,
    private val claimsOf: (Long) -> List<Claim> = { emptyList() },
) {
    private val ancestorsCache = mutableMapOf<Long, Set<Long>>()

    fun evaluate(
        criterion: Criterion,
        chain: List<Long>,
    ): Verdict {
        val findings = criterion.judged(chain).flatMap { node -> findingsOn(criterion, node) }
        val outcome =
            when {
                findings.any { it.outcome == Outcome.NEGATIVE } -> Outcome.NEGATIVE
                findings.any { it.outcome == Outcome.POSITIVE } -> Outcome.POSITIVE
                else -> null
            }
        return Verdict(criterion.id, outcome, findings)
    }

    /**
     * The facts about one company that make [criterion] fire, whatever its scope: whether they count for
     * a brand depends on where the company is in its chain ([Criterion.judged]).
     */
    fun findingsOn(
        criterion: Criterion,
        node: Long,
    ): List<Finding> = criterion.rules.flatMap { rule -> findings(criterion, rule, node) }

    private fun findings(
        criterion: Criterion,
        rule: Rule,
        node: Long,
    ): List<Finding> =
        when (rule.match) {
            Match.INDUSTRY ->
                industriesOf(node).mapNotNull { industry ->
                    val hit =
                        rule.numericValues.firstOrNull { target ->
                            industry == target || (rule.subclasses && target in ancestors(industry))
                        } ?: return@mapNotNull null
                    Finding(
                        criterion = criterion.id,
                        outcome = rule.outcome,
                        entity = "Q$node",
                        entityLabel = labelOf(node),
                        matched = "Q$industry",
                        matchedLabel = describeMatch(industry, hit),
                        reason = rule.reason,
                        source = "https://www.wikidata.org/wiki/Q$node#P452",
                    )
                }
            Match.CLAIM ->
                claimsOf(node)
                    .filter { it.fact.type == "listed_in" && it.fact.list in rule.values }
                    .filter { c -> rule.activities.isEmpty() || c.fact.activities.any { it in rule.activities } }
                    .map { claim ->
                        Finding(
                            criterion = criterion.id,
                            outcome = rule.outcome,
                            entity = "Q$node",
                            entityLabel = labelOf(node),
                            matched = claim.id,
                            matchedLabel =
                                "${claim.fact.list} ${claim.fact.edition}: " +
                                    claim.fact.activities.joinToString { "($it)" } + " — \"${claim.subjectName}\"",
                            reason = rule.reason,
                            source = claim.evidence.first().url,
                            activities =
                                claim.fact.activities.filter {
                                    rule.activities.isEmpty() ||
                                        it in rule.activities
                                },
                        )
                    }
            // Judged on the scanned product, by the app.
            Match.PRODUCT -> emptyList()
        }

    /** "arms industry", or "firearms industry (⊂ arms industry)" when matched through a subclass. */
    private fun describeMatch(
        value: Long,
        target: Long,
    ): String = if (value == target) labelOf(value) else "${labelOf(value)} (⊂ ${labelOf(target)})"

    /** All superclasses of [cls], transitively (cycles in Wikidata's class graph are tolerated). */
    private fun ancestors(cls: Long): Set<Long> =
        ancestorsCache.getOrPut(cls) {
            val seen = mutableSetOf<Long>()
            val queue = ArrayDeque(superclassesOf(cls))
            while (queue.isNotEmpty()) {
                val c = queue.removeFirst()
                if (seen.add(c)) queue += superclassesOf(c)
            }
            seen
        }
}
