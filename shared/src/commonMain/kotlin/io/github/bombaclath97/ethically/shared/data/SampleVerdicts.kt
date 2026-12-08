// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.data

import io.github.bombaclath97.ethically.core.products.Product
import io.github.bombaclath97.ethically.shared.model.BrandVerdict
import io.github.bombaclath97.ethically.shared.model.Company
import io.github.bombaclath97.ethically.shared.model.CriterionInfo
import io.github.bombaclath97.ethically.shared.model.CriterionResult
import io.github.bombaclath97.ethically.shared.model.Finding
import io.github.bombaclath97.ethically.shared.model.Light
import io.github.bombaclath97.ethically.shared.model.LocalizedText
import io.github.bombaclath97.ethically.shared.model.Scope

/** Where verdicts come from: the database built by the importer, or built-in samples when it is missing. */
interface VerdictRepository {
    /** [query] is a brand name; null when unknown. */
    suspend fun find(query: String): BrandVerdict?

    /** A verdict known directly by barcode, without asking Open Food Facts: only the samples have them. */
    suspend fun findBarcode(barcode: String): BrandVerdict? = null

    /** The Open Food Facts fields [productCriteria] reads. */
    val productFields: Set<String> get() = emptySet()

    /** The criteria judged on the scanned product itself (environmental impact, palm oil...). */
    suspend fun productCriteria(product: Product): List<CriterionResult> = emptyList()

    /** Every criterion, in display order: for the user to choose the ones that matter to them. */
    suspend fun criteria(): List<CriterionInfo> = emptyList()

    /** When the data was built (ISO instant), for the credits; null for the samples. */
    val builtAt: String? get() = null
}

private val weapons = LocalizedText.of("Weapons", it = "Armi")
private val occupation = LocalizedText.of("Occupation", it = "Occupazione")
private val fossilFuels = LocalizedText.of("Fossil fuels", it = "Combustibili fossili")

private fun noData(
    id: String,
    name: LocalizedText,
) = CriterionResult(id, name, Light.NO_DATA)

/** Example queries shown on the home screen of a build without the database: fictional, like the samples. */
val EXAMPLES = listOf("Example Brand", "Quiet Example")

/**
 * FICTIONAL examples, used when the app was built without the database (a fresh clone, before
 * `importer app-db`): no real company, brand or barcode, so nothing here can be mistaken for a fact. Marked
 * [BrandVerdict.isSample] and shown as such.
 */
object SampleVerdicts : VerdictRepository {
    private val brand = Company("Example Brand", "")
    private val group = Company("Example Group", "")
    private val quiet = Company("Quiet Example", "")

    /** In the 200-299 range, reserved for in-store numbering: never a real product's barcode. */
    const val EXAMPLE_BARCODE = "2000000000008"

    private val samples: Map<String, BrandVerdict> =
        listOf(
            listOf(EXAMPLE_BARCODE, "example brand") to
                BrandVerdict(
                    brand = brand,
                    chain = listOf(brand, group),
                    criteria =
                        listOf(
                            CriterionResult(
                                id = "fossil-fuels",
                                name = fossilFuels,
                                light = Light.RED,
                                findings =
                                    listOf(
                                        Finding(
                                            group,
                                            LocalizedText.of(
                                                "oil, gas or coal industry (example)",
                                                it = "settore petrolio, gas o carbone (esempio)",
                                            ),
                                            LocalizedText.of("example finding", it = "dato di esempio"),
                                            "https://example.org/",
                                        ),
                                    ),
                            ),
                            noData("occupation", occupation),
                            noData("weapons", weapons),
                        ),
                    isSample = true,
                ),
            listOf("quiet example") to
                BrandVerdict(
                    brand = quiet,
                    chain = listOf(quiet),
                    criteria =
                        listOf(
                            noData("fossil-fuels", fossilFuels),
                            noData("occupation", occupation),
                            noData("weapons", weapons),
                        ),
                    isSample = true,
                ),
        ).flatMap { (keys, verdict) -> keys.map { it to verdict } }.toMap()

    override suspend fun criteria(): List<CriterionInfo> =
        listOf(
            CriterionInfo("fossil-fuels", fossilFuels, Scope.GROUP),
            CriterionInfo("occupation", occupation, Scope.GROUP),
            CriterionInfo("weapons", weapons, Scope.GROUP),
        )

    override suspend fun find(query: String): BrandVerdict? = samples[query.trim().lowercase()]

    override suspend fun findBarcode(barcode: String): BrandVerdict? = find(barcode)
}
