// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.claims

import io.github.bombaclath97.ethically.importer.criteria.Criterion
import io.github.bombaclath97.ethically.importer.criteria.Evaluator
import io.github.bombaclath97.ethically.importer.criteria.Match
import io.github.bombaclath97.ethically.importer.criteria.Outcome
import io.github.bombaclath97.ethically.importer.criteria.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClaimsTest {
    /** Excerpt of the real wikitext (rows 4, 5, 10 and 157 of the 2025 table). */
    private val wikitext =
        """
        == List of companies operating in West Bank settlements (2025) ==
        Below are the 158 companies...
        {| class="wikitable sortable"
        ! No.
        ! Business enterprise
        ! Listed activity
        ! Home state
        |-
        | 4
        | [[Saltwater|Saltwater – Coastal Laboratories Ltd.]]
        | (g)
        | Israel
        |-
        | 5
        | [[Roomly]]
        | (e)
        | United States
        |-
        | 10
        | [[Sunfield Renewable Energies|Northgate Investments Ltd.]]
        | (g)
        | Israel
        |-
        | 76
        | {{ill|Quarrystone Israel|qid=Q106}}
        | (a), (g)
        | Israel
        |-
        | 157
        | {{ill|Z.Q.X. Example Ltd.|he|דוגמה בעמ}}
        | (e), (g)
        | Israel
        |}
        == List of companies operating in West Bank settlements (2026) ==
        """.trimIndent()

    @Test
    fun `parses links, interlanguage links and activity codes`() {
        val rows = WikiTable.parse(wikitext, "(2025)")
        assertEquals(listOf(4, 5, 10, 76, 157), rows.map { it.number })
        assertEquals("Saltwater – Coastal Laboratories Ltd.", rows[0].name)
        assertEquals("Saltwater", rows[0].enwikiTitle)
        assertEquals("Roomly", rows[1].name)
        assertEquals("Quarrystone Israel", rows[3].name)
        assertEquals("Q106", rows[3].qid)
        assertEquals("Z.Q.X. Example Ltd.", rows[4].name)
        assertEquals("דוגמה בעמ", rows[4].hewikiTitle)
        assertNull(rows[4].enwikiTitle)
        assertEquals(listOf("e", "g"), rows[4].activities)
        assertEquals("United States", rows[1].homeState)
    }

    @Test
    fun `legal forms are stripped for name matching`() {
        assertEquals("roomly", stripLegalSuffix("Roomly Inc."))
        assertEquals("bank harbor b m", stripLegalSuffix("Bank Harbor B.M."))
        assertEquals(
            "ejemplo actividades de construccion y servicios",
            stripLegalSuffix("Ejemplo Actividades de Construcción y Servicios S.A."),
        )
    }

    @Test
    fun `a link whose title shares no word with the name is uncertain`() {
        assertTrue(sharesAWord("Saltwater – Coastal Laboratories Ltd.", "Saltwater"))
        assertTrue(sharesAWord("Bank Meadow le-Israel B.M.", "Bank Meadow"))
        assertFalse(sharesAWord("Northgate Investments Ltd.", "Sunfield Renewable Energies"))
    }

    @Test
    fun `a claim on a controlling company makes the brand red`() {
        val claim =
            Claim(
                id = "ohchr-2025-005",
                subject = "Q2",
                subjectName = "Roomly Inc.",
                subjectMatch = SubjectMatch.ENWIKI_LINK,
                fact = Fact("listed_in", "ohchr-settlements-db", 2025, listOf("e"), "United States"),
                evidence = listOf(ClaimEvidence("https://example.org/report")),
                observed = "2025-09-26",
            )
        val criterion =
            Criterion(
                "occupation",
                "Occupation",
                "",
                listOf(
                    Rule(
                        Match.CLAIM,
                        listOf("ohchr-settlements-db"),
                        outcome = Outcome.NEGATIVE,
                        reason = "in the UN database",
                    ),
                ),
            )
        val claimsOf = { id: Long -> if (id == 2L) listOf(claim) else emptyList() }
        val evaluator = Evaluator({ emptySet() }, { emptySet() }, { "Q$it" }, claimsOf)
        val v = evaluator.evaluate(criterion, listOf(1, 2)) // brand 1 controlled by listed company 2
        assertEquals(Outcome.NEGATIVE, v.outcome)
        assertEquals(listOf("e"), v.findings.single().activities)
        assertEquals("https://example.org/report", v.findings.single().source)
    }

    @Test
    fun `a claim rule can be limited to some activities, and shows only those`() {
        val excluded =
            Claim(
                id = "nbim-1",
                subject = "Q2",
                subjectName = "Big Group",
                subjectMatch = SubjectMatch.NAME,
                fact = Fact("listed_in", "nbim-exclusions", 2026, listOf("tobacco", "coal")),
                evidence = listOf(ClaimEvidence("https://example.org/decision")),
                observed = "2010-01-19",
            )

        fun criterion(vararg activities: String) =
            Criterion(
                "c",
                "C",
                "",
                listOf(
                    Rule(
                        Match.CLAIM,
                        listOf("nbim-exclusions"),
                        outcome = Outcome.NEGATIVE,
                        reason = "excluded",
                        activities = activities.toList(),
                    ),
                ),
            )
        val evaluator = Evaluator({ emptySet() }, { emptySet() }, { "Q$it" }, { listOf(excluded) })
        assertEquals(
            listOf("coal"),
            evaluator
                .evaluate(criterion("coal"), listOf(2))
                .findings
                .single()
                .activities,
        )
        assertEquals(null, evaluator.evaluate(criterion("nuclear-weapons"), listOf(2)).outcome)
    }
}
