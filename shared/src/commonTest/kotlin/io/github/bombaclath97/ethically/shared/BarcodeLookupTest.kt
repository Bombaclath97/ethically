// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared

import io.github.bombaclath97.ethically.shared.data.BarcodeLookup
import io.github.bombaclath97.ethically.shared.data.BarcodeResult
import io.github.bombaclath97.ethically.shared.data.VerdictRepository
import io.github.bombaclath97.ethically.shared.model.BrandVerdict
import io.github.bombaclath97.ethically.shared.model.Company
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val SPREADY = "2000000000015"
private const val LIPSTICK = "2000000000039"

/** Knows two brands: Hazel Foods alone, and Spready -> Hazel Foods. */
private object FakeRepository : VerdictRepository {
    private val hazelFoods = Company("Hazel Foods", "Q101")
    private val spready = Company("Spready", "Q102")

    override suspend fun find(query: String): BrandVerdict? =
        when (query.lowercase()) {
            "hazel foods" -> BrandVerdict(hazelFoods, listOf(hazelFoods), emptyList(), isSample = false)
            "spready" -> BrandVerdict(spready, listOf(spready, hazelFoods), emptyList(), isSample = false)
            else -> null
        }
}

class BarcodeLookupTest {
    /** Spready is on Open Food Facts; the lipstick only on Open Beauty Facts, with an unknown brand. */
    private val openFacts =
        MockEngine { request ->
            val url = request.url.toString()
            when {
                "openfoodfacts" in url && SPREADY in url ->
                    respond("""{"status":1,"product":{"product_name":"Spready","brands":"Hazel Foods, Spready"}}""")
                "openbeautyfacts" in url && LIPSTICK in url ->
                    respond("""{"status":1,"product":{"product_name":"Rouge","brands":"Unknown Cosmetics"}}""")
                else -> respondError(HttpStatusCode.NotFound, """{"status":0}""")
            }
        }

    private fun lookup(engine: MockEngine = openFacts) = BarcodeLookup(FakeRepository, HttpClient(engine))

    @Test
    fun `barcode to product to the most specific brand`() =
        runTest {
            val r = assertIs<BarcodeResult.Found>(lookup().lookUp(SPREADY))
            assertEquals("Spready", r.verdict.brand.name)
            assertEquals("Spready", r.verdict.product?.brand)
            assertEquals(false, r.verdict.product?.brandInferred)
            assertEquals("https://world.openfoodfacts.org/product/$SPREADY", r.verdict.product?.url)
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
            assertEquals(BarcodeResult.ProductNotFound, lookup().lookUp("20000011"))
        }

    @Test
    fun `network trouble is not "not found"`() =
        runTest {
            assertEquals(BarcodeResult.Offline, lookup(MockEngine { throw IOException("no network") }).lookUp(SPREADY))
            val serverDown = MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }
            assertEquals(BarcodeResult.Offline, lookup(serverDown).lookUp(SPREADY))
        }
}
