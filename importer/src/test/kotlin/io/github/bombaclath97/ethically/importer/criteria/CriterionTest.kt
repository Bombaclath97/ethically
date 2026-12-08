// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.criteria

import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CriterionTest {
    private val criterion =
        Criterion(
            id = "occupation",
            name = "Occupation",
            description = "English description",
            rules =
                listOf(
                    Rule(
                        Match.CLAIM,
                        listOf("ohchr-settlements-db"),
                        outcome = Outcome.NEGATIVE,
                        reason = "in the UN database",
                    ),
                ),
            glossary = mapOf("e" to "services", "g" to "natural resources"),
            note = "English note",
            translations =
                mapOf(
                    "it" to
                        CriterionText(
                            name = "Occupazione",
                            reason = "nel database ONU",
                            glossary =
                                mapOf(
                                    "e" to "servizi",
                                ),
                        ),
                ),
        )

    @Test
    fun `translated fields replace English, missing ones fall back`() {
        val italian = criterion.localized("it")
        assertEquals("Occupazione", italian.name)
        assertEquals("English description", italian.description) // not translated: English
        assertEquals("nel database ONU", italian.rules.single().reason)
        assertEquals(mapOf("e" to "servizi", "g" to "natural resources"), italian.glossary) // merged per code
        assertEquals("English note", italian.note)
    }

    @Test
    fun `product rules need canonical values and a product criterion, any criterion may be limited to databases`() {
        val rule = Rule(Match.PRODUCT, listOf("en:leaping-bunny"), outcome = Outcome.POSITIVE, reason = "", field = "f")
        assertFailsWith<IllegalArgumentException> { rule.copy(values = listOf("en:Leaping bunny")) }
        assertFailsWith<IllegalArgumentException> { Criterion("x", "X", "", listOf(rule)) } // scope: group
        Criterion("x", "X", "", listOf(rule), scope = Scope.PRODUCT, databases = listOf("openbeautyfacts"))
        // A group criterion may be limited too: hidden on scanned products of other databases.
        criterion.copy(databases = listOf("openbeautyfacts"))
    }

    @Test
    fun `every criterion in data loads`() {
        val all = CriterionLoader.load(Path("../data/criteria"))
        assertTrue(all.size >= 10)
        assertEquals(all.size, all.map { it.id }.toSet().size, "duplicate criterion ids")
        for (c in all) {
            // Every rule has a translated reason: one for all, or one per rule.
            for ((lang, t) in c.translations) {
                assertTrue(t.reason != null || t.reasons.size == c.rules.size, "${c.id}/$lang: reasons")
            }
        }
    }

    @Test
    fun `unknown language means English`() {
        assertSame(criterion, criterion.localized("xx"))
    }

    @Test
    fun `per-rule reasons are translated rule by rule`() {
        val c =
            Criterion(
                id = "tobacco",
                name = "Tobacco",
                description = "",
                rules =
                    listOf(
                        Rule(Match.INDUSTRY, listOf("Q907703"), outcome = Outcome.NEGATIVE, reason = "industry"),
                        Rule(Match.CLAIM, listOf("nbim-exclusions"), outcome = Outcome.NEGATIVE, reason = "excluded"),
                    ),
                checked = "Wikidata",
                translations =
                    mapOf(
                        "it" to CriterionText(reasons = listOf("settore", "escluso"), checked = "Wikidata (it)"),
                    ),
            )
        val it = c.localized("it")
        assertEquals(listOf("settore", "escluso"), it.rules.map { r -> r.reason })
        assertEquals("Wikidata (it)", it.checked)
    }
}
