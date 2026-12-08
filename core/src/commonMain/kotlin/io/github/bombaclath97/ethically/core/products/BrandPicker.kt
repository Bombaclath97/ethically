// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.core.products

private const val MAX_NAME_WORDS = 3

/** A brand name to try, and whether it was guessed from the product name rather than listed. */
data class BrandGuess(
    val name: String,
    val inferred: Boolean,
)

/** [R]: what a brand name resolves to (the importer's resolution, the app's verdict...). */
data class PickedBrand<R>(
    val guess: BrandGuess,
    val resolution: R,
    /** Every guess tried, with whether it resolved: for the "why" screen. */
    val tried: List<Pair<BrandGuess, Boolean>>,
)

object BrandPicker {
    /**
     * Listed brands, then the first words of the product name as a fallback
     * ("L'Étoile Paris Lumière ..." -> "L'Étoile Paris", "L'Étoile"), longest first. The fallback also
     * covers listed "brands" that are really legal entities ("FIZZ-POP SERVICES SA/NV").
     */
    fun guesses(product: Product): List<BrandGuess> {
        val listed = product.brands.map { BrandGuess(it, inferred = false) }
        val words =
            product.name
                .orEmpty()
                .split(' ')
                .filter { it.isNotBlank() }
        val fromName =
            (minOf(MAX_NAME_WORDS, words.size) downTo 1).map { n ->
                BrandGuess(words.take(n).joinToString(" "), inferred = true)
            }
        return (listed + fromName).distinctBy { it.name.lowercase() }
    }

    /**
     * Resolves the guesses ([resolve] returns null when a name is unknown) and keeps the most specific:
     * the one with the longest control chain ([chainLength]; "Hazel Foods, Spready": Spready -> Hazel Foods beats
     * Hazel Foods alone; ties go to the earlier guess). Listed brands always win over names guessed from the
     * product name. Inline, so that [resolve] may suspend.
     */
    inline fun <R : Any> pick(
        product: Product,
        chainLength: (R) -> Int,
        resolve: (String) -> R?,
    ): PickedBrand<R>? {
        val attempts = guesses(product).map { it to resolve(it.name) }
        val tried = attempts.map { (g, r) -> g to (r != null) }
        val resolved = attempts.mapNotNull { (g, r) -> r?.let { g to it } }
        val best =
            (resolved.filterNot { it.first.inferred }.ifEmpty { resolved })
                .maxByOrNull { chainLength(it.second) } // keeps the first among equals
                ?: return null
        return PickedBrand(best.first, best.second, tried)
    }
}
