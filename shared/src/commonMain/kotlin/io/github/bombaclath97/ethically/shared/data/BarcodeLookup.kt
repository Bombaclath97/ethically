// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.data

import io.github.bombaclath97.ethically.core.products.BrandPicker
import io.github.bombaclath97.ethically.core.products.OpenFacts
import io.github.bombaclath97.ethically.core.products.Product
import io.github.bombaclath97.ethically.shared.model.BrandVerdict
import io.github.bombaclath97.ethically.shared.model.Company
import io.github.bombaclath97.ethically.shared.model.CriterionResult
import io.github.bombaclath97.ethically.shared.model.ProductInfo
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.io.IOException

private const val USER_AGENT = "ethically-app/0.1 (open source ethical shopping project)"
private const val TIMEOUT_MS = 10_000L

/** What a barcode led to. */
sealed interface BarcodeResult {
    data class Found(
        val verdict: BrandVerdict,
    ) : BarcodeResult

    /** No Open *Facts database knows the barcode. */
    data object ProductNotFound : BarcodeResult

    /** Open *Facts could not be reached. */
    data object Offline : BarcodeResult
}

/**
 * Barcode -> product on Open Food Facts / Open Beauty Facts / Open Products Facts (only the barcode is
 * sent) -> the most specific of its brands in our data ([BrandPicker]) -> verdict.
 */
class BarcodeLookup(
    private val repository: VerdictRepository,
    private val http: HttpClient = HttpClient { install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MS } },
) {
    /** Answers already received in this session: a product does not change while the app is open. */
    private val products = mutableMapOf<String, Product?>()

    suspend fun lookUp(barcode: String): BarcodeResult =
        repository.findBarcode(barcode)?.let { BarcodeResult.Found(it) } ?: fromOpenFacts(barcode)

    private suspend fun fromOpenFacts(barcode: String): BarcodeResult {
        val product =
            try {
                products.getOrPut(barcode) { fetch(barcode) }
            } catch (_: IOException) {
                return BarcodeResult.Offline
            }
        return product?.let { verdictFor(it) } ?: BarcodeResult.ProductNotFound
    }

    private suspend fun verdictFor(product: Product): BarcodeResult {
        val productCriteria = repository.productCriteria(product)
        val picked =
            BrandPicker.pick(product, { it.chain.size }) { repository.find(it) }
                ?: return BarcodeResult.Found(unknownBrand(product, productCriteria))
        val info = ProductInfo(product.name, picked.guess.name, picked.guess.inferred, product.source, product.url)
        val verdict = picked.resolution
        // Criteria meant for other kinds of product (e.g. cosmetics ones on a food product) are left out.
        val groupCriteria = verdict.criteria.filter { it.databases?.contains(product.source) != false }
        return BarcodeResult.Found(verdict.copy(product = info, criteria = productCriteria + groupCriteria))
    }

    /** None of the brands is in our data: still worth showing what is known about the product itself. */
    private fun unknownBrand(
        product: Product,
        productCriteria: List<CriterionResult>,
    ): BrandVerdict {
        val listed = product.brands.joinToString()
        val subject = Company(product.brands.firstOrNull() ?: product.name ?: product.barcode, "")
        return BrandVerdict(
            brand = subject,
            chain = listOf(subject),
            criteria = productCriteria,
            isSample = false,
            product = ProductInfo(product.name, listed, false, product.source, product.url),
            brandKnown = false,
        )
    }

    /** The first database that has it; null when none does. Throws [IOException] on network trouble. */
    private suspend fun fetch(barcode: String): Product? {
        for ((db, base) in OpenFacts.DATABASES) {
            val response =
                http.get(OpenFacts.url(base, barcode, repository.productFields)) {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                }
            if (response.status.value !in OpenFacts.ANSWER_STATUSES) throw IOException("HTTP ${response.status}")
            OpenFacts.parse(db, barcode, response.bodyAsText())?.let { return it }
        }
        return null
    }
}
