// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.model

/**
 * A text in several languages, falling back to English: criteria and their explanations come from
 * data (the YAML files in `data/criteria/`, with `translations`), not from the app's string resources.
 */
data class LocalizedText(
    val byLanguage: Map<String, String>,
) {
    fun get(language: String): String = byLanguage[language] ?: byLanguage.getValue(DEFAULT_LANGUAGE)

    companion object {
        const val DEFAULT_LANGUAGE = "en"

        fun of(
            en: String,
            it: String? = null,
        ) = LocalizedText(
            buildMap {
                put("en", en)
                it?.let { put("it", it) }
            },
        )
    }
}

enum class Light { RED, GREEN, NO_DATA }

/** What a criterion judges: the group controlling the brand, or the scanned product itself. */
enum class Scope { GROUP, PRODUCT }

/** A company in the control chain, from the brand up to its ultimate owner. */
data class Company(
    val name: String,
    /** Wikidata QID, e.g. "Q102". */
    val qid: String,
)

/** One fact that made a criterion fire, and where to check it. */
data class Finding(
    val company: Company,
    val reason: LocalizedText,
    val detail: LocalizedText,
    val sourceUrl: String,
)

data class CriterionResult(
    val id: String,
    val name: LocalizedText,
    val light: Light,
    val findings: List<Finding> = emptyList(),
    /** E.g. the source's own caveat, shown with the findings. */
    val note: LocalizedText? = null,
    val scope: Scope = Scope.GROUP,
    /**
     * The sources looked at. With [Light.NO_DATA] it means "nothing found there"; without it, there was
     * nothing to look at (e.g. the product has no ingredient list).
     */
    val checked: LocalizedText? = null,
    /** Off unless the user turns it on: a personal choice (e.g. vegan), not everyone's concern. */
    val optIn: Boolean = false,
    /**
     * The Open *Facts databases of scanned products this criterion is shown for (e.g. cosmetics criteria
     * only for Open Beauty Facts products); null for all.
     */
    val databases: Set<String>? = null,
)

data class BrandVerdict(
    val brand: Company,
    /** The brand first, then each company controlling the previous one. */
    val chain: List<Company>,
    val criteria: List<CriterionResult>,
    /** True for built-in examples (an app built without the database). */
    val isSample: Boolean,
    /** The scanned product the brand was found from; null when searched by name. */
    val product: ProductInfo? = null,
    /**
     * False when none of the product's brands is in our data (e.g. not on Wikidata): then there is no
     * control chain and no group criteria, only the product's own.
     */
    val brandKnown: Boolean = true,
)

/** A product from Open Food Facts (or Beauty/Products Facts), and which of its brands was used. */
data class ProductInfo(
    val name: String?,
    /** The brand used, or, when none is known, the brands listed on the product (comma-separated). */
    val brand: String,
    /** The brand was guessed from the product name, not listed on the product. */
    val brandInferred: Boolean,
    /** e.g. "openfoodfacts". */
    val source: String,
    val url: String,
)
