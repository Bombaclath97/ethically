package org.chifinanzi.importer.criteria

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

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
    fun `unknown language means English`() {
        assertSame(criterion, criterion.localized("xx"))
    }
}
