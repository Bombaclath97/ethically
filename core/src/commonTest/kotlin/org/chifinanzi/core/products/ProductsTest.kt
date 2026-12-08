// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-only

package org.chifinanzi.core.products

import org.chifinanzi.core.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProductsTest {
    @Test
    fun `valid and invalid barcodes`() {
        assertTrue(Barcode.isValid("3017620422003")) // Nutella, EAN-13
        assertTrue(Barcode.isValid("8076800195057")) // Barilla Spaghetti n.5
        assertTrue(Barcode.isValid("96385074")) // EAN-8
        assertFalse(Barcode.isValid("3017620422004")) // wrong check digit
        assertFalse(Barcode.isValid("30176204220")) // too short for EAN-13, bad check
        assertFalse(Barcode.isValid("abc"))
    }

    @Test
    fun `brands are split, trimmed and deduplicated`() {
        assertEquals(listOf("Ferrero", "Nutella"), splitBrands("Ferrero, Nutella, nutella ,"))
        assertEquals(emptyList(), splitBrands(""))
        assertEquals(emptyList(), splitBrands(null))
    }

    @Test
    fun `without listed brands the product name is used, longest prefix first`() {
        val p = Product("1", "L'Oréal Paris Infaillible 120", emptyList(), "openbeautyfacts")
        val guesses = BrandPicker.guesses(p)
        assertEquals(listOf("L'Oréal Paris Infaillible", "L'Oréal Paris", "L'Oréal"), guesses.map { it.name })
        assertTrue(guesses.all { it.inferred })
    }

    /** A resolved brand: its control chain. */
    private fun found(
        qid: String,
        vararg chain: String,
    ): List<String> = listOf(qid) + chain

    @Suppress("UNUSED_PARAMETER", "FunctionOnlyReturningConstant")
    private fun missing(name: String): List<String>? = null

    @Test
    fun `the most specific brand wins`() {
        // "Ferrero, Nutella": Nutella -> Ferrero is more specific than Ferrero alone.
        val p = Product("3017620422003", "Nutella", listOf("Ferrero", "Nutella"), "openfoodfacts")
        val picked =
            BrandPicker.pick(p, List<String>::size) { name ->
                when (name) {
                    "Ferrero" -> found("Q269792")
                    "Nutella" -> found("Q207542", "Q269792")
                    else -> missing(name)
                }
            }
        assertEquals("Nutella", picked?.guess?.name)
    }

    @Test
    fun `unresolvable brands are skipped`() {
        val p = Product("1", "Spaghetti", listOf("BARILLA NORGE ASbarilla", "Barilla"), "openfoodfacts")
        val picked =
            BrandPicker.pick(p, List<String>::size) { name ->
                if (name ==
                    "Barilla"
                ) {
                    found("Q762787")
                } else {
                    missing(name)
                }
            }
        assertEquals("Barilla", picked?.guess?.name)
        // Listed brands, then the product-name fallback ("Spaghetti"), which does not resolve.
        assertEquals(listOf(false, true, false), picked?.tried?.map { it.second })
    }

    @Test
    fun `falls back to the product name when listed brands are legal entities`() {
        val p = Product("5449000000996", "Coca-Cola Original", listOf("COCA-COLA SERVICES SA/NV"), "openfoodfacts")
        val picked =
            BrandPicker.pick(p, List<String>::size) { name ->
                if (name ==
                    "Coca-Cola"
                ) {
                    found("Q2813", "Q3295867")
                } else {
                    missing(name)
                }
            }
        assertEquals("Coca-Cola", picked?.guess?.name)
        assertTrue(picked?.guess?.inferred == true)
    }

    @Test
    fun `listed brands beat names guessed from the product`() {
        // Even if the guessed name has a longer chain, a listed brand that resolves wins.
        val p = Product("1", "Kinder Bueno", listOf("Ferrero"), "openfoodfacts")
        val picked =
            BrandPicker.pick(p, List<String>::size) { name ->
                when (name) {
                    "Ferrero" -> found("Q269792")
                    "Kinder Bueno" -> found("Q1", "Q2", "Q269792")
                    else -> missing(name)
                }
            }
        assertEquals("Ferrero", picked?.guess?.name)
    }

    @Test
    fun `open facts answers are parsed, misses and garbage are null`() {
        val ok = """{"status":1,"product":{"product_name":"Nutella","brands":"Ferrero, Nutella"}}"""
        val p = OpenFacts.parse("openfoodfacts", "3017620422003", ok)
        assertEquals(listOf("Ferrero", "Nutella"), p?.brands)
        assertEquals("https://world.openfoodfacts.org/product/3017620422003", p?.url)
        assertNull(OpenFacts.parse("openfoodfacts", "1", """{"status":0,"status_verbose":"product not found"}"""))
        assertNull(OpenFacts.parse("openfoodfacts", "1", "<html>error</html>"))
    }

    @Test
    fun `extra fields become facts, and product rules match them`() {
        val body =
            """{"status":1,"product":{"product_name":"Nutella","brands":"Ferrero","ecoscore_grade":"f",""" +
                """"ingredients_analysis_tags":["en:palm-oil","en:vegetarian"],""" +
                """"labels_tags":[],"nutriscore_grade":"unknown"}}"""
        val p = OpenFacts.parse("openfoodfacts", "3017620422003", body)!!
        assertEquals(listOf("f"), p.facts["ecoscore_grade"])
        assertEquals(setOf("ecoscore_grade", "ingredients_analysis_tags"), p.facts.keys) // empty and "unknown" dropped
        val rules =
            listOf(
                ProductRule(0, "green-score", "ecoscore_grade", setOf("d", "e", "f"), Outcome.NEGATIVE),
                ProductRule(1, "palm-oil", "ingredients_analysis_tags", setOf("en:palm-oil-free"), Outcome.POSITIVE),
            )
        assertEquals(listOf("f"), matchProductRules(rules, p).map { it.value })
        assertEquals("F", displayValue("f"))
        assertEquals("palm oil", displayValue("en:palm-oil"))
        assertTrue("fields=code,product_name,brands,ecoscore_grade" in OpenFacts.url("b", "1", setOf("ecoscore_grade")))
    }

    @Test
    fun `labels the taxonomy does not know match in canonical form`() {
        assertEquals("en:leaping-bunny", canonicalTag("en:Leaping bunny"))
        assertEquals("fr:cruelty-free-vegan", canonicalTag("fr:Cruelty free & Vegan"))
        assertEquals("en:vegan-org", canonicalTag("en:Vegan.org"))
        assertEquals("d", canonicalTag("d"))
        // Real Open Beauty Facts labels (Superdrug, 08433862): one rule, one match per label.
        val p =
            Product(
                "08433862",
                "Hand wash",
                listOf("Superdrug"),
                "openbeautyfacts",
                mapOf("labels_tags" to listOf("en:vegan", "en:Leaping Bunny", "en:leaping-bunny", "en:organic")),
            )
        val rule =
            ProductRule(0, "cruelty-free-label", "labels_tags", setOf("en:leaping-bunny"), Outcome.POSITIVE)
        assertEquals(listOf("en:Leaping Bunny"), matchProductRules(listOf(rule), p).map { it.value })
        assertEquals("Leaping Bunny", displayValue("en:Leaping Bunny"))
    }

    @Test
    fun `nothing resolves means no pick`() {
        val p = Product("1", "Generic", listOf("Unknown"), "openfoodfacts")
        assertNull(BrandPicker.pick(p, List<String>::size) { missing(it) })
    }
}
