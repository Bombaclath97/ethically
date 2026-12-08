// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-only

package org.chifinanzi.shared

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import org.chifinanzi.shared.data.BarcodeLookup
import org.chifinanzi.shared.data.BarcodeResult
import org.chifinanzi.shared.data.VerdictRepository
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.model.Company
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val NUTELLA = "3017620422003"
private const val LIPSTICK = "3600523614806"

/** Knows two brands: Ferrero alone, and Nutella -> Ferrero. */
private object FakeRepository : VerdictRepository {
    private val ferrero = Company("Ferrero", "Q269792")
    private val nutella = Company("Nutella", "Q212193")

    override suspend fun find(query: String): BrandVerdict? =
        when (query.lowercase()) {
            "ferrero" -> BrandVerdict(ferrero, listOf(ferrero), emptyList(), isSample = false)
            "nutella" -> BrandVerdict(nutella, listOf(nutella, ferrero), emptyList(), isSample = false)
            else -> null
        }
}

class BarcodeLookupTest {
    /** Nutella is on Open Food Facts; the lipstick only on Open Beauty Facts, with an unknown brand. */
    private val openFacts =
        MockEngine { request ->
            val url = request.url.toString()
            when {
                "openfoodfacts" in url && NUTELLA in url ->
                    respond("""{"status":1,"product":{"product_name":"Nutella","brands":"Ferrero, Nutella"}}""")
                "openbeautyfacts" in url && LIPSTICK in url ->
                    respond("""{"status":1,"product":{"product_name":"Rouge","brands":"Unknown Cosmetics"}}""")
                else -> respondError(HttpStatusCode.NotFound, """{"status":0}""")
            }
        }

    private fun lookup(engine: MockEngine = openFacts) = BarcodeLookup(FakeRepository, HttpClient(engine))

    @Test
    fun `barcode to product to the most specific brand`() =
        runTest {
            val r = assertIs<BarcodeResult.Found>(lookup().lookUp(NUTELLA))
            assertEquals("Nutella", r.verdict.brand.name)
            assertEquals("Nutella", r.verdict.product?.brand)
            assertEquals(false, r.verdict.product?.brandInferred)
            assertEquals("https://world.openfoodfacts.org/product/$NUTELLA", r.verdict.product?.url)
        }

    @Test
    fun `falls through to the other databases, and an unknown brand still gives a verdict`() =
        runTest {
            val r = assertIs<BarcodeResult.Found>(lookup().lookUp(LIPSTICK))
            assertEquals(false, r.verdict.brandKnown) // still shown, with what is known about the product
            assertEquals("Unknown Cosmetics", r.verdict.brand.name)
            assertEquals("openbeautyfacts", r.verdict.product?.source)
        }

    @Test
    fun `a barcode nobody knows`() =
        runTest {
            assertEquals(BarcodeResult.ProductNotFound, lookup().lookUp("96385074"))
        }

    @Test
    fun `network trouble is not "not found"`() =
        runTest {
            assertEquals(BarcodeResult.Offline, lookup(MockEngine { throw IOException("no network") }).lookUp(NUTELLA))
            val serverDown = MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }
            assertEquals(BarcodeResult.Offline, lookup(serverDown).lookUp(NUTELLA))
        }
}
