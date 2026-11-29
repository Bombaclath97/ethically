package org.chifinanzi.core.products

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

data class Product(
    val barcode: String,
    val name: String?,
    /** Brands as listed on Open Food Facts, in their order (often "group, brand"). */
    val brands: List<String>,
    /** Which Open *Facts database had it, e.g. "openfoodfacts". */
    val source: String,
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

    private val json = Json { ignoreUnknownKeys = true }

    fun url(
        base: String,
        barcode: String,
    ) = "$base/api/v2/product/$barcode.json?fields=$FIELDS"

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
        return response?.product?.takeIf { response.status == 1 }?.let {
            Product(barcode, it.name?.takeIf(String::isNotBlank), splitBrands(it.brands), db)
        }
    }
}

@Serializable
private data class ApiResponse(
    val status: Int = 0,
    val product: ApiProduct? = null,
)

@Serializable
private data class ApiProduct(
    @SerialName("product_name") val name: String? = null,
    val brands: String? = null,
)

/** "Ferrero, Nutella" -> [Ferrero, Nutella]; blanks and case-insensitive duplicates dropped. */
fun splitBrands(raw: String?): List<String> =
    raw
        .orEmpty()
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
