// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-only

package org.chifinanzi.importer.claims

import org.chifinanzi.importer.criteria.Criterion
import org.chifinanzi.importer.criteria.Evaluator
import org.chifinanzi.importer.criteria.Match
import org.chifinanzi.importer.criteria.Outcome
import org.chifinanzi.importer.criteria.Rule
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
        | [[Ahava|Ahava – Dead Sea Laboratories Ltd.]]
        | (g)
        | Israel
        |-
        | 5
        | [[Airbnb]]
        | (e)
        | United States
        |-
        | 10
        | [[Energix Renewable Energies|Amot Investments Ltd.]]
        | (g)
        | Israel
        |-
        | 76
        | {{ill|Hanson Israel|qid=Q136290772}}
        | (a), (g)
        | Israel
        |-
        | 157
        | {{ill|Z.M.H. Hammerman Ltd.|he|צמח המרמן}}
        | (e), (g)
        | Israel
        |}
        == List of companies operating in West Bank settlements (2026) ==
        """.trimIndent()

    @Test
    fun `parses links, interlanguage links and activity codes`() {
        val rows = WikiTable.parse(wikitext, "(2025)")
        assertEquals(listOf(4, 5, 10, 76, 157), rows.map { it.number })
        assertEquals("Ahava – Dead Sea Laboratories Ltd.", rows[0].name)
        assertEquals("Ahava", rows[0].enwikiTitle)
        assertEquals("Airbnb", rows[1].name)
        assertEquals("Hanson Israel", rows[3].name)
        assertEquals("Q136290772", rows[3].qid)
        assertEquals("Z.M.H. Hammerman Ltd.", rows[4].name)
        assertEquals("צמח המרמן", rows[4].hewikiTitle)
        assertNull(rows[4].enwikiTitle)
        assertEquals(listOf("e", "g"), rows[4].activities)
        assertEquals("United States", rows[1].homeState)
    }

    @Test
    fun `legal forms are stripped for name matching`() {
        assertEquals("airbnb", stripLegalSuffix("Airbnb Inc."))
        assertEquals("bank hapoalim b m", stripLegalSuffix("Bank Hapoalim B.M."))
        assertEquals(
            "acs actividades de construccion y servicios",
            stripLegalSuffix("ACS Actividades de Construcción y Servicios S.A."),
        )
    }

    @Test
    fun `a link whose title shares no word with the name is uncertain`() {
        assertTrue(sharesAWord("Ahava – Dead Sea Laboratories Ltd.", "Ahava"))
        assertTrue(sharesAWord("Bank Leumi le-Israel B.M.", "Bank Leumi"))
        assertFalse(sharesAWord("Amot Investments Ltd.", "Energix Renewable Energies"))
    }

    @Test
    fun `a claim on a controlling company makes the brand red`() {
        val claim =
            Claim(
                id = "ohchr-2025-005",
                subject = "Q2",
                subjectName = "Airbnb Inc.",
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
