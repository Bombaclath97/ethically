// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.bombaclath97.ethically.core.AppDatabase
import io.github.bombaclath97.ethically.core.products.Product
import io.github.bombaclath97.ethically.shared.data.DatabaseVerdictRepository
import io.github.bombaclath97.ethically.shared.data.IncompatibleDatabaseException
import io.github.bombaclath97.ethically.shared.model.Light
import io.github.bombaclath97.ethically.shared.model.Scope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DatabaseVerdictRepositoryTest {
    private val file = File.createTempFile("ethically-test", ".db").also { it.delete() }

    @AfterTest
    fun cleanup() {
        file.delete()
    }

    /** Brand 1 "Tripsy.com" -> 2 "Tripsy Holdings" (listed by OHCHR); 3 "Tripsy" is a less connected namesake. */
    private fun build(schema: Int = AppDatabase.SCHEMA_VERSION): DatabaseVerdictRepository {
        val db = BundledSQLiteDriver().open(file.path)
        AppDatabase.CREATE.forEach(db::execSQL)
        listOf(
            "INSERT INTO meta VALUES ('schema_version', '$schema'), ('built_at', '2026-11-30T00:00:00Z')",
            "INSERT INTO entity VALUES (1, 'Tripsy.com'), (2, 'Tripsy Holdings'), (3, 'Tripsy (film)')",
            "INSERT INTO name VALUES ('tripsy com', 1, 0), ('tripsy', 1, 0), ('tripsy', 3, 1)",
            "INSERT INTO controller VALUES (1, 2), (2, 1)", // a cycle in the data must not loop
            "INSERT INTO criterion VALUES ('weapons', 0, 'group', NULL, 0), ('occupation', 1, 'group', NULL, 0), " +
                "('palm-oil', 2, 'product', NULL, 0), ('cruelty-free', 3, 'brand', 'openbeautyfacts', 0), " +
                "('animal-testing', 4, 'owners', NULL, 0), ('vegan', 5, 'product', 'openbeautyfacts', 1)",
            "INSERT INTO criterion_text VALUES ('weapons', 'en', 'Weapons', NULL, 'Wikidata', 'Arms industry'), " +
                "('weapons', 'it', 'Armi', NULL, 'Wikidata', 'Industria delle armi'), " +
                "('occupation', 'en', 'Occupation', 'UN caveat', 'UN database', 'Settlements'), " +
                "('occupation', 'it', 'Occupazione', 'Avvertenza ONU', 'database ONU', 'Insediamenti'), " +
                "('palm-oil', 'en', 'Palm oil', NULL, 'ingredients', 'Contains palm oil'), " +
                "('cruelty-free', 'en', 'Cruelty-free', NULL, 'Leaping Bunny', 'Certified brand'), " +
                "('animal-testing', 'en', 'Animal testing in the group', NULL, 'PETA', 'Owners testing'), " +
                "('vegan', 'en', 'Vegan', NULL, 'ingredients', 'Vegan product')",
            "INSERT INTO product_rule VALUES " +
                "(0, 'palm-oil', 'ingredients_analysis_tags', 'en:palm-oil', 'negative'), " +
                "(1, 'palm-oil', 'ingredients_analysis_tags', 'en:palm-oil-free', 'positive'), " +
                "(2, 'vegan', 'ingredients_analysis_tags', 'en:non-vegan', 'negative')",
            "INSERT INTO product_rule_text VALUES (0, 'en', 'contains palm oil'), (1, 'en', 'palm oil free'), " +
                "(2, 'en', 'not vegan')",
            // Brand-scoped facts count only on the brand, owner-scoped ones only on its owners.
            "INSERT INTO finding VALUES (0, 2, 'occupation', 'negative', 'https://example.org/report'), " +
                "(1, 1, 'cruelty-free', 'positive', 'https://example.org/1'), " +
                "(2, 2, 'cruelty-free', 'negative', 'https://example.org/2'), " +
                "(3, 2, 'animal-testing', 'negative', 'https://example.org/3'), " +
                "(4, 1, 'animal-testing', 'negative', 'https://example.org/4')",
            "INSERT INTO finding_text VALUES (0, 'en', 'in the UN database', '(e) services'), " +
                "(0, 'it', 'nel database ONU', '(e) servizi'), (1, 'en', 'certified', ''), " +
                "(2, 'en', 'tests', ''), (3, 'en', 'tests', ''), (4, 'en', 'tests', '')",
        ).forEach(db::execSQL)
        return DatabaseVerdictRepository(db)
    }

    @Test
    fun `finds a brand by normalized name and walks up the chain`() =
        runTest {
            val v = build().use { it.find("  TRIPSY.COM ") }!!
            assertEquals(listOf("Tripsy.com", "Tripsy Holdings"), v.chain.map { it.name })
            assertEquals(listOf("Q1", "Q2"), v.chain.map { it.qid })
            assertEquals(false, v.isSample)
        }

    @Test
    fun `the best ranked namesake wins`() =
        runTest {
            assertEquals("Tripsy.com", build().use { it.find("Tripsy") }?.brand?.name)
        }

    @Test
    fun `a finding on a controller colors the brand, with texts in every language`() =
        runTest {
            val v = build().use { it.find("tripsy.com") }!!
            // Product criteria: only when scanning.
            assertEquals(listOf("weapons", "occupation", "cruelty-free", "animal-testing"), v.criteria.map { it.id })
            assertEquals(Light.NO_DATA, v.criteria[0].light)
            assertEquals("Wikidata", v.criteria[0].checked?.get("en")) // looked, nothing found
            val occupation = v.criteria[1]
            assertEquals(Light.RED, occupation.light)
            val f = occupation.findings.single()
            assertEquals("Tripsy Holdings", f.company.name)
            assertEquals("nel database ONU", f.reason.get("it"))
            assertEquals("(e) services", f.detail.get("de"))
            assertEquals("Avvertenza ONU", occupation.note?.get("it"))
        }

    @Test
    fun `brand and owners scopes pick their part of the chain`() =
        runTest {
            val v = build().use { it.find("tripsy.com") }!!
            val brand = v.criteria.single { it.id == "cruelty-free" }
            assertEquals(Light.GREEN, brand.light) // the owner's negative fact is not about this brand
            assertEquals(listOf("Q1"), brand.findings.map { it.company.qid })
            val owners = v.criteria.single { it.id == "animal-testing" }
            assertEquals(Light.RED, owners.light) // the brand's own fact is not about its owners
            assertEquals(listOf("https://example.org/3"), owners.findings.map { it.sourceUrl })
        }

    @Test
    fun `a criterion on the owners of a brand nobody controls has nothing to look at`() =
        runTest {
            build().use { repo ->
                val db = BundledSQLiteDriver().open(file.path)
                db.execSQL("DELETE FROM controller")
                db.close()
                val owners = repo.find("tripsy.com")!!.criteria.single { it.id == "animal-testing" }
                assertEquals(Light.NO_DATA, owners.light)
                assertNull(owners.checked)
            }
        }

    @Test
    fun `product criteria can be limited to some Open Facts databases`() =
        runTest {
            build().use { repo ->
                val facts = mapOf("ingredients_analysis_tags" to listOf("en:non-vegan"))
                val food = Product("1", "Cheese", emptyList(), "openfoodfacts", facts)
                assertEquals(listOf("palm-oil"), repo.productCriteria(food).map { it.id })
                val cream = food.copy(source = "openbeautyfacts")
                val vegan = repo.productCriteria(cream).single { it.id == "vegan" }
                assertEquals(Light.RED, vegan.light)
            }
        }

    @Test
    fun `lists every criterion in order, with its scope and description`() =
        runTest {
            val criteria = build().use { it.criteria() }
            assertEquals(
                listOf("weapons", "occupation", "palm-oil", "cruelty-free", "animal-testing", "vegan"),
                criteria.map { it.id },
            )
            // Brand and owners criteria are shown with the group.
            assertEquals(
                listOf(Scope.GROUP, Scope.GROUP, Scope.PRODUCT, Scope.GROUP, Scope.GROUP, Scope.PRODUCT),
                criteria.map { it.scope },
            )
            assertEquals("Armi", criteria[0].name.get("it"))
            assertEquals(listOf("vegan"), criteria.filter { it.optIn }.map { it.id }) // off until turned on

            assertEquals("Industria delle armi", criteria[0].description?.get("it"))
            assertEquals("Contains palm oil", criteria[2].description?.get("it")) // falls back to English
        }

    @Test
    fun `product rules judge the scanned product`() =
        runTest {
            build().use { repo ->
                assertEquals(setOf("ingredients_analysis_tags"), repo.productFields)
                val spready =
                    Product(
                        "1",
                        "Spready",
                        emptyList(),
                        "openfoodfacts",
                        mapOf(
                            "ingredients_analysis_tags" to listOf("en:palm-oil"),
                        ),
                    )
                val palm = repo.productCriteria(spready).single { it.id == "palm-oil" }
                assertEquals(Light.RED, palm.light)
                assertEquals(Scope.PRODUCT, palm.scope)
                assertEquals(
                    "contains palm oil",
                    palm.findings
                        .single()
                        .reason
                        .get("it"),
                )
                // The reason says it all: no detail for a rule with a single value.
                assertEquals(
                    "",
                    palm.findings
                        .single()
                        .detail
                        .get("en"),
                )
                // No ingredient analysis on the product: "no data", not "nothing found".
                val bare = repo.productCriteria(spready.copy(facts = emptyMap())).single { it.id == "palm-oil" }
                assertEquals(Light.NO_DATA, bare.light)
                assertNull(bare.checked)
            }
        }

    @Test
    fun `unknown names are not found`() =
        runTest {
            build().use {
                assertNull(it.find("nothing like this"))
                assertNull(it.find("!!!"))
            }
        }

    @Test
    fun `refuses a database built for another schema`() {
        assertFailsWith<IncompatibleDatabaseException> { build(schema = 999) }
    }
}
