// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.core.products

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class Product(
    val barcode: String,
    val name: String?,
    /** Brands as listed on Open Food Facts, in their order (often "group, brand"). */
    val brands: List<String>,
    /** Which Open *Facts database had it, e.g. "openfoodfacts". */
    val source: String,
    /** The other fields asked for (see [OpenFacts.url]), as lists of strings: "ecoscore_grade" -> ["d"]. */
    val facts: Map<String, List<String>> = emptyMap(),
) {
    val url: String get() = "https://world.$source.org/product/$barcode"
}

/**
 * The Open *Facts databases (ODbL): food, cosmetics, everything else, tried in this order.
 * Only the barcode is sent; the answer is used to pick the brand and is not stored in our data.
 */
object OpenFacts {
    val DATABASES: List<Pair<String, String>> =
        listOf(
            "openfoodfacts" to "https://world.openfoodfacts.org",
            "openbeautyfacts" to "https://world.openbeautyfacts.org",
            "openproductsfacts" to "https://world.openproductsfacts.org",
        )

    /** HTTP statuses that are an answer (404 = not in this database), as opposed to trouble. */
    val ANSWER_STATUSES = setOf(200, 404)

    private const val FIELDS = "code,product_name,brands"

    /** Values Open Food Facts uses for "not computed": the same as no value. */
    private val NO_VALUE = setOf("", "unknown", "not-applicable")

    private val json = Json { ignoreUnknownKeys = true }

    /** The API URL for [barcode], asking for name, brands and [extraFields] (e.g. the fields product rules read). */
    fun url(
        base: String,
        barcode: String,
        extraFields: Set<String> = emptySet(),
    ) = "$base/api/v2/product/$barcode.json?fields=" + (listOf(FIELDS) + extraFields.sorted()).joinToString(",")

    /** The product in an API answer, or null when the answer says "not found" (or is not JSON at all). */
    fun parse(
        db: String,
        barcode: String,
        body: String,
    ): Product? {
        // A non-JSON answer (e.g. an HTML error page) just means "not found here".
        val response =
            try {
                json.decodeFromString(ApiResponse.serializer(), body)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        val product = response?.takeIf { it.status == 1 }?.product ?: return null
        val name = (product["product_name"] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
        val brands = splitBrands((product["brands"] as? JsonPrimitive)?.contentOrNull)
        val facts =
            (product - setOf("product_name", "brands"))
                .mapValues { (_, v) -> strings(v).filterNot { it in NO_VALUE } }
                .filterValues { it.isNotEmpty() }
        return Product(barcode, name, brands, db, facts)
    }

    /** A JSON value as strings: "d" -> [d], ["en:vegan", "en:organic"] -> both, anything else -> none. */
    private fun strings(value: JsonElement): List<String> =
        when (value) {
            is JsonPrimitive -> listOfNotNull(value.contentOrNull)
            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            else -> emptyList()
        }
}

@Serializable
private data class ApiResponse(
    val status: Int = 0,
    val product: JsonObject? = null,
)

/** "Hazel Foods, Spready" -> [Hazel Foods, Spready]; blanks and case-insensitive duplicates dropped. */
fun splitBrands(raw: String?): List<String> =
    raw
        .orEmpty()
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
