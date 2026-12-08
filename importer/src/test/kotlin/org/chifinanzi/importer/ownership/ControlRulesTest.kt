// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-only

package org.chifinanzi.importer.ownership

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ControlRulesTest {
    private fun controlOf(vararg edges: RawEdge): Map<Long, Boolean> =
        classifyControl(edges.toList()).associate { it.edge.owner to it.controlling }

    @Test
    fun `explicit share decides control`() {
        val result = controlOf(RawEdge(1, 10, "P127", 0.6), RawEdge(1, 11, "P127", 0.287))
        assertEquals(mapOf(10L to true, 11L to false), result)
    }

    @Test
    fun `sole owned-by without share is control`() {
        assertEquals(mapOf(10L to true), controlOf(RawEdge(1, 10, "P127")))
    }

    @Test
    fun `several owned-by without share are not control`() {
        // Listed companies: BlackRock, Vanguard, ... without shares.
        val result = controlOf(RawEdge(1, 10, "P127"), RawEdge(1, 11, "P127"))
        assertEquals(mapOf(10L to false, 11L to false), result)
    }

    @Test
    fun `manufacturer is ignored when a real ownership edge exists`() {
        // Pepsi: parent PepsiCo, also bottled under licence by Mattoni in Hungary.
        val result = controlOf(RawEdge(1, 10, "P749"), RawEdge(1, 20, "P176"))
        assertEquals(mapOf(10L to true, 20L to false), result)
    }

    @Test
    fun `manufacturer is the fallback when nothing else is known`() {
        // Oreo: only P176 statements.
        val result = controlOf(RawEdge(1, 10, "P176"), RawEdge(1, 11, "P176"))
        assertEquals(mapOf(10L to true, 11L to true), result)
    }

    @Test
    fun `percent shares are read as fractions`() {
        assertEquals(0.287, normalizeShare(28.7)!!, 1e-9)
        assertEquals(0.5, normalizeShare(0.5)!!, 1e-9)
        assertEquals(1.0, normalizeShare(1.0)!!, 1e-9)
        assertEquals(1.0, normalizeShare(100.0)!!, 1e-9)
    }

    @Test
    fun `nonsense shares are dropped`() {
        assertNull(normalizeShare(250.0))
        assertNull(normalizeShare(-0.1))
        assertNull(normalizeShare(null))
    }

    @Test
    fun `edges limited to other countries do not count`() {
        // Kellogg's after the 2023 split: Kellanova everywhere, WK Kellogg Co only in USA (Q30) and Canada (Q16).
        val kellanova = RawEdge(1, 10, "P127")
        val wkKellogg = RawEdge(1, 11, "P127", places = setOf(30L, 16L))
        val result = classifyControl(listOf(kellanova, wkKellogg), Territory.ITALY)
        assertEquals(listOf(true, false), result.map { it.controlling })
        assertEquals(listOf(true, false), result.map { it.inTerritory })
    }

    @Test
    fun `edges limited to the territory or a region containing it count`() {
        val italy = RawEdge(1, 10, "P749", places = setOf(38L))
        val europe = RawEdge(2, 10, "P749", places = setOf(46L))
        assertEquals(listOf(true), classifyControl(listOf(italy)).map { it.controlling })
        assertEquals(listOf(true), classifyControl(listOf(europe)).map { it.controlling })
    }

    @Test
    fun `out of territory edges do not make the local owned-by ambiguous`() {
        // Without territory, two P127 without share would mean "no control" for both.
        val local = RawEdge(1, 10, "P127")
        val abroad = RawEdge(1, 11, "P127", places = setOf(30L))
        assertEquals(mapOf(10L to true, 11L to false), controlOf(local, abroad))
    }

    @Test
    fun `brand-of means ownership for a pure brand`() {
        // Ferrero lists Nutella among its brands: Nutella (a brand item) is controlled by Ferrero.
        val result = classifyControl(listOf(RawEdge(1, 10, "P1716")), ownedIsCompany = false)
        assertEquals(listOf(true), result.map { it.controlling })
    }

    @Test
    fun `brand-of does not make a retailer the owner of a company`() {
        // A fuel distributor listing Shell as its brand does not control Royal Dutch Shell (a company).
        val result = classifyControl(listOf(RawEdge(1, 10, "P1716")), ownedIsCompany = true)
        assertEquals(listOf(false), result.map { it.controlling })
    }
}
