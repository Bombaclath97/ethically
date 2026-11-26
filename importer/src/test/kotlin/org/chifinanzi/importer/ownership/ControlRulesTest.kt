package org.chifinanzi.importer.ownership

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ControlRulesTest {
    private fun controlOf(vararg edges: RawEdge): Map<Long, Boolean> =
        classifyControl(edges.toList()).associate { (e, c) ->
            e.owner to
                c
        }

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
}
