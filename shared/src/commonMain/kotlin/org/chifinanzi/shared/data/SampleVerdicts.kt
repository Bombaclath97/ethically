// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-only

package org.chifinanzi.shared.data

import org.chifinanzi.core.products.Product
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.model.Company
import org.chifinanzi.shared.model.CriterionInfo
import org.chifinanzi.shared.model.CriterionResult
import org.chifinanzi.shared.model.Finding
import org.chifinanzi.shared.model.Light
import org.chifinanzi.shared.model.LocalizedText
import org.chifinanzi.shared.model.Scope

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

private val occupationReason =
    LocalizedText.of(
        "in the UN (OHCHR) database of business enterprises involved in settlements",
        it = "nel database ONU (OHCHR) delle imprese coinvolte negli insediamenti",
    )
private val activityE =
    LocalizedText.of(
        "(e) provision of services and utilities supporting the maintenance and existence of settlements, " +
            "including transport",
        it = "(e) servizi e utenze che sostengono il mantenimento e l'esistenza degli insediamenti, trasporti compresi",
    )
private val ohchrNote =
    LocalizedText.of(
        "According to the UN, the listing \"does not purport to constitute a judicial or quasi-judicial process of " +
            "any kind, nor does it provide any legal characterization\" (A/HRC/60/19).",
        it =
            "Secondo l'ONU l'elenco \"non costituisce un processo giudiziario o quasi-giudiziario di alcun tipo, " +
                "né fornisce una qualificazione giuridica\" (A/HRC/60/19).",
    )
private const val OHCHR_REPORT = "https://www.un.org/unispal/wp-content/uploads/2025/09/a-hrc-60-19-aev.pdf"

private fun noData(
    id: String,
    name: LocalizedText,
) = CriterionResult(id, name, Light.NO_DATA)

/**
 * Real results of `importer verdict` (November 2026), frozen as examples: used when the app was built
 * without the database (a fresh clone, before `importer app-db`). Marked [BrandVerdict.isSample] and shown as such.
 */
object SampleVerdicts : VerdictRepository {
    private val nutella = Company("Nutella", "Q212193")
    private val ferrero = Company("Ferrero S.p.A.", "Q269792")
    private val booking = Company("Booking.com", "Q4035313")
    private val bookingHoldings = Company("Booking Holdings", "Q18674747")
    private val shell = Company("Royal Dutch Shell", "Q154950")

    private val samples: Map<String, BrandVerdict> =
        listOf(
            listOf("3017620422003", "nutella") to
                BrandVerdict(
                    brand = nutella,
                    chain = listOf(nutella, ferrero),
                    criteria =
                        listOf(
                            noData("fossil-fuels", fossilFuels),
                            noData("occupation", occupation),
                            noData("weapons", weapons),
                        ),
                    isSample = true,
                ),
            listOf("booking.com", "booking") to
                BrandVerdict(
                    brand = booking,
                    chain = listOf(booking, bookingHoldings),
                    criteria =
                        listOf(
                            noData("fossil-fuels", fossilFuels),
                            CriterionResult(
                                id = "occupation",
                                name = occupation,
                                light = Light.RED,
                                findings =
                                    listOf(
                                        Finding(booking, occupationReason, activityE, OHCHR_REPORT),
                                        Finding(bookingHoldings, occupationReason, activityE, OHCHR_REPORT),
                                    ),
                                note = ohchrNote,
                            ),
                            noData("weapons", weapons),
                        ),
                    isSample = true,
                ),
            listOf("shell") to
                BrandVerdict(
                    brand = shell,
                    chain = listOf(shell),
                    criteria =
                        listOf(
                            CriterionResult(
                                id = "fossil-fuels",
                                name = fossilFuels,
                                light = Light.RED,
                                findings =
                                    listOf(
                                        Finding(
                                            shell,
                                            LocalizedText.of(
                                                "oil, gas or coal industry (Wikidata P452)",
                                                it = "settore petrolio, gas o carbone (Wikidata P452)",
                                            ),
                                            LocalizedText.of("petroleum industry", it = "industria petrolifera"),
                                            "https://www.wikidata.org/wiki/Q154950#P452",
                                        ),
                                    ),
                            ),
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
