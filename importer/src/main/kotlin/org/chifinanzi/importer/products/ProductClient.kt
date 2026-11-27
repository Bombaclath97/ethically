package org.chifinanzi.importer.products

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

private const val USER_AGENT = "chifinanzi-importer/0.1 (open source ethical shopping project)"
private const val HTTP_OK = 200
private const val FIELDS = "code,product_name,brands"

/** The Open *Facts databases (ODbL), tried in order: food, cosmetics, everything else. */
private val DATABASES =
    listOf(
        "openfoodfacts" to "https://world.openfoodfacts.org",
        "openbeautyfacts" to "https://world.openbeautyfacts.org",
        "openproductsfacts" to "https://world.openproductsfacts.org",
    )

private val json = Json { ignoreUnknownKeys = true }

data class Product(
    val barcode: String,
    val name: String?,
    /** Brands as listed on Open Food Facts, in their order (often "group, brand"). */
    val brands: List<String>,
    /** Which Open *Facts database had it. */
    val source: String,
) {
    val url: String get() = "https://world.$source.org/product/$barcode"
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

/**
 * Looks a barcode up on Open Food Facts / Open Beauty Facts / Open Products Facts.
 * Answers are cached on disk ([cacheDir]/products/<db>-<barcode>.json): one request per product, ever.
 */
class ProductClient(
    cacheDir: Path,
) {
    private val dir = cacheDir.resolve("products")
    private val http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()

    fun lookup(barcode: String): Product? =
        DATABASES
            .asSequence()
            .mapNotNull { (db, base) -> fetch(db, base, barcode)?.let { parse(db, barcode, it) } }
            .firstOrNull()

    private fun parse(
        db: String,
        barcode: String,
        body: String,
    ): Product? {
        // A non-JSON answer (e.g. an HTML error page) just means "not found here".
        val response =
            try {
                json.decodeFromString(ApiResponse.serializer(), body)
            } catch (_: SerializationException) {
                return null
            }
        return response.product?.takeIf { response.status == 1 }?.let {
            Product(barcode, it.name?.takeIf(String::isNotBlank), splitBrands(it.brands), db)
        }
    }

    /** Cached answer, or a fresh one (then cached). Null on network trouble: not cached, retried next time. */
    private fun fetch(
        db: String,
        base: String,
        barcode: String,
    ): String? {
        val cached = dir.resolve("$db-$barcode.json")
        if (cached.exists()) return cached.readText()
        return download(base, barcode)?.also {
            dir.createDirectories()
            cached.writeText(it)
        }
    }

    private fun download(
        base: String,
        barcode: String,
    ): String? {
        val request =
            HttpRequest
                .newBuilder(URI("$base/api/v2/product/$barcode.json?fields=$FIELDS"))
                .header("User-Agent", USER_AGENT)
                .GET()
                .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        // 404 = not in this database: a valid answer, cached too so we don't ask again.
        return response.body().takeIf { response.statusCode() in CACHEABLE }
    }
}

private const val HTTP_NOT_FOUND = 404
private val CACHEABLE = setOf(HTTP_OK, HTTP_NOT_FOUND)

/** "Ferrero, Nutella" -> [Ferrero, Nutella]; blanks and case-insensitive duplicates dropped. */
fun splitBrands(raw: String?): List<String> =
    raw
        .orEmpty()
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
