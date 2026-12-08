// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-only

package org.chifinanzi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NamesTest {
    @Test
    fun foldsAccentsAndPunctuation() {
        assertEquals("l oreal paris", normalizeName("L'Oréal Paris"))
        assertEquals("nestle", normalizeName("  Nestlé  "))
        assertEquals("booking com", normalizeName("Booking.com"))
        assertEquals("haagen dazs", normalizeName("Häagen-Dazs"))
        assertEquals("lowenbrau", normalizeName("LÖWENBRÄU"))
        assertEquals("orsted", normalizeName("Ørsted"))
        assertEquals("", normalizeName("—"))
    }

    @Test
    fun ignoresCombiningMarks() {
        assertEquals("nestle", normalizeName("Nestlé"))
    }
}

class ChainTest {
    private val graph = mapOf(1L to listOf(2L), 2L to listOf(3L, 4L), 3L to listOf(1L))

    @Test
    fun walksUpBreadthFirstAndStopsOnCycles() {
        assertEquals(listOf(1L, 2L, 3L, 4L), controlChain(1) { graph[it].orEmpty() })
    }

    @Test
    fun respectsMaxDepth() {
        assertEquals(listOf(1L, 2L), controlChain(1, maxDepth = 1) { graph[it].orEmpty() })
    }

    @Test
    fun scopePicksTheCompaniesThatCount() {
        val chain = listOf(1L, 2L, 3L)
        assertEquals(chain, chainFor(AppDatabase.SCOPE_GROUP, chain))
        assertEquals(listOf(1L), chainFor(AppDatabase.SCOPE_BRAND, chain))
        assertEquals(listOf(2L, 3L), chainFor(AppDatabase.SCOPE_OWNERS, chain))
        assertEquals(emptyList(), chainFor(AppDatabase.SCOPE_OWNERS, listOf(1L)))
        assertEquals(emptyList(), chainFor(AppDatabase.SCOPE_PRODUCT, chain))
    }

    @Test
    fun negativeWins() {
        assertEquals(Outcome.NEGATIVE, lightOf(listOf(Outcome.POSITIVE, Outcome.NEGATIVE)))
        assertEquals(Outcome.POSITIVE, lightOf(listOf(Outcome.POSITIVE)))
        assertNull(lightOf(emptyList()))
    }
}
