// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared

import io.github.bombaclath97.ethically.shared.data.EXAMPLES
import io.github.bombaclath97.ethically.shared.data.SampleVerdicts
import io.github.bombaclath97.ethically.shared.model.Light
import io.github.bombaclath97.ethically.shared.model.LocalizedText
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SampleVerdictsTest {
    @Test
    fun `finds a sample by barcode or by brand, case and spaces ignored`() =
        runTest {
            assertEquals("Example Brand", SampleVerdicts.find(SampleVerdicts.EXAMPLE_BARCODE)?.brand?.name)
            assertEquals("Quiet Example", SampleVerdicts.find("  QUIET example ")?.brand?.name)
            assertNull(SampleVerdicts.find("unknown brand"))
        }

    @Test
    fun `every example on the home screen resolves`() =
        runTest {
            EXAMPLES.forEach { assertNotNull(SampleVerdicts.find(it), it) }
        }

    @Test
    fun `samples are marked as such and cover every criterion`() =
        runTest {
            EXAMPLES.mapNotNull { SampleVerdicts.find(it) }.forEach { v ->
                assertEquals(true, v.isSample)
                assertEquals(setOf("weapons", "occupation", "fossil-fuels"), v.criteria.map { it.id }.toSet())
            }
        }

    @Test
    fun `the criteria to choose from are those of the samples`() =
        runTest {
            val ids = SampleVerdicts.criteria().map { it.id }.toSet()
            EXAMPLES.mapNotNull { SampleVerdicts.find(it) }.forEach { v ->
                assertEquals(ids, v.criteria.map { it.id }.toSet())
            }
        }

    @Test
    fun `a red light always comes with at least one finding`() =
        runTest {
            EXAMPLES
                .mapNotNull { SampleVerdicts.find(it) }
                .flatMap { it.criteria }
                .filter { it.light == Light.RED }
                .forEach { assertEquals(true, it.findings.isNotEmpty(), it.id) }
        }

    @Test
    fun `localized text falls back to English`() {
        val text = LocalizedText.of("Weapons", it = "Armi")
        assertEquals("Armi", text.get("it"))
        assertEquals("Weapons", text.get("de"))
    }
}
