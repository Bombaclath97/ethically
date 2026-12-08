// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.criteria

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EvaluatorTest {
    private val arms = 392933L
    private val firearms = 1000L // subclass of arms industry
    private val food = 2000L

    private val criterion =
        Criterion(
            id = "weapons",
            name = "Weapons",
            description = "",
            rules =
                listOf(
                    Rule(Match.INDUSTRY, listOf("Q$arms"), subclasses = true, Outcome.NEGATIVE, "arms industry"),
                ),
        )

    private fun evaluator(industries: Map<Long, Set<Long>>) =
        Evaluator(
            industriesOf = { industries[it].orEmpty() },
            superclassesOf = { if (it == firearms) setOf(arms) else emptySet() },
            labelOf = { "Q$it" },
        )

    @Test
    fun `fires on a controlling company, not only on the brand`() {
        // brand 1 (food) <- group 2 (arms): the brand is red because of its group.
        val v = evaluator(mapOf(1L to setOf(food), 2L to setOf(arms))).evaluate(criterion, listOf(1, 2))
        assertEquals(Outcome.NEGATIVE, v.outcome)
        assertEquals(listOf("Q2"), v.findings.map { it.entity })
    }

    @Test
    fun `matches subclasses of the target industry`() {
        val v = evaluator(mapOf(1L to setOf(firearms))).evaluate(criterion, listOf(1))
        assertEquals(Outcome.NEGATIVE, v.outcome)
        assertEquals("Q$firearms (⊂ Q$arms)", v.findings.single().matchedLabel)
    }

    @Test
    fun `no data means no verdict, not a green light`() {
        val v = evaluator(mapOf(1L to setOf(food))).evaluate(criterion, listOf(1))
        assertNull(v.outcome)
        assertEquals(emptyList(), v.findings)
    }

    @Test
    fun `subclass matching can be turned off`() {
        val strict = criterion.copy(rules = criterion.rules.map { it.copy(subclasses = false) })
        val v = evaluator(mapOf(1L to setOf(firearms))).evaluate(strict, listOf(1))
        assertNull(v.outcome)
    }

    @Test
    fun `brand scope ignores the controllers, owners scope ignores the brand`() {
        // brand 1 (arms) <- group 2 (arms)
        val e = evaluator(mapOf(1L to setOf(arms), 2L to setOf(arms)))
        val brand = e.evaluate(criterion.copy(scope = Scope.BRAND), listOf(1, 2))
        assertEquals(listOf("Q1"), brand.findings.map { it.entity })
        val owners = e.evaluate(criterion.copy(scope = Scope.OWNERS), listOf(1, 2))
        assertEquals(listOf("Q2"), owners.findings.map { it.entity })
        assertNull(e.evaluate(criterion.copy(scope = Scope.OWNERS), listOf(1)).outcome)
        // The app database stores facts per company, whatever the scope.
        assertEquals(1, e.findingsOn(criterion.copy(scope = Scope.OWNERS), 1).size)
    }

    @Test
    fun `tolerates cycles in the class graph`() {
        // Wikidata has some P279 cycles: a <-> b. Must terminate and simply not match.
        val e = Evaluator({ setOf(10L) }, { if (it == 10L) setOf(11L) else setOf(10L) }, { "Q$it" })
        assertNull(e.evaluate(criterion, listOf(1)).outcome)
    }
}
