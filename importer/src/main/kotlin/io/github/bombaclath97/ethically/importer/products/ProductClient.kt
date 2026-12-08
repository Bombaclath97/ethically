// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.products

import io.github.bombaclath97.ethically.core.products.OpenFacts
import io.github.bombaclath97.ethically.core.products.Product
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

private const val HEX = 16
private const val USER_AGENT = "ethically-importer/0.1 (open source ethical shopping project)"

/**
 * Looks a barcode up on Open Food Facts / Open Beauty Facts / Open Products Facts, asking also for the
 * [extraFields] product rules read.
 * Answers are cached on disk ([cacheDir]/products/<db>-<barcode>[-<fields hash>].json): one request per
 * product and set of fields, ever.
 */
class ProductClient(
    cacheDir: Path,
    private val extraFields: Set<String> = emptySet(),
) {
    private val dir = cacheDir.resolve("products")
    private val http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()

    fun lookup(barcode: String): Product? =
        OpenFacts.DATABASES
            .asSequence()
            .mapNotNull { (db, base) -> fetch(db, base, barcode)?.let { OpenFacts.parse(db, barcode, it) } }
            .firstOrNull()

    /** Cached answer, or a fresh one (then cached). Null on network trouble: not cached, retried next time. */
    private fun fetch(
        db: String,
        base: String,
        barcode: String,
    ): String? {
        val suffix =
            if (extraFields.isEmpty()) {
                ""
            } else {
                "-" +
                    extraFields
                        .sorted()
                        .joinToString(",")
                        .hashCode()
                        .toUInt()
                        .toString(HEX)
            }
        val cached = dir.resolve("$db-$barcode$suffix.json")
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
                .newBuilder(URI(OpenFacts.url(base, barcode, extraFields)))
                .header("User-Agent", USER_AGENT)
                .GET()
                .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        // 404 = not in this database: a valid answer, cached too so we don't ask again.
        return response.body().takeIf { response.statusCode() in OpenFacts.ANSWER_STATUSES }
    }
}
