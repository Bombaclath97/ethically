package org.chifinanzi.importer.products

import org.chifinanzi.importer.ownership.Resolution

private const val MAX_NAME_WORDS = 3

/** A brand name to try, and whether it was guessed from the product name rather than listed. */
data class BrandGuess(
    val name: String,
    val inferred: Boolean,
)

data class PickedBrand(
    val guess: BrandGuess,
    val resolution: Resolution,
    /** Every guess tried, with whether it resolved: for the "why" screen. */
    val tried: List<Pair<BrandGuess, Boolean>>,
)

object BrandPicker {
    /**
     * Listed brands, then the first words of the product name as a fallback
     * ("L'Oréal Paris Infaillible ..." -> "L'Oréal Paris", "L'Oréal"), longest first. The fallback also
     * covers listed "brands" that are really legal entities ("COCA-COLA SERVICES SA/NV").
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
     * Resolves the guesses and keeps the most specific: the one with the longest control chain
     * ("Ferrero, Nutella": Nutella -> Ferrero beats Ferrero alone; ties go to the earlier guess).
     * Listed brands always win over names guessed from the product name.
     */
    fun pick(
        product: Product,
        resolve: (String) -> Resolution,
    ): PickedBrand? {
        val attempts = guesses(product).map { it to resolve(it.name) }
        val tried = attempts.map { (g, r) -> g to (r.qid != null) }
        val resolved = attempts.filter { it.second.qid != null }
        val best =
            (resolved.filterNot { it.first.inferred }.ifEmpty { resolved })
                .maxByOrNull { it.second.chain.size } // keeps the first among equals
                ?: return null
        return PickedBrand(best.first, best.second, tried)
    }
}
