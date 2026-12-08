// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.core.products

import io.github.bombaclath97.ethically.core.Outcome

/**
 * A rule on the scanned product: [field] (from Open Food Facts) has one of [values], compared as
 * [canonicalTag]s.
 */
data class ProductRule(
    val id: Long,
    val criterion: String,
    val field: String,
    val values: Set<String>,
    val outcome: Outcome,
)

/** One rule that matched, and the value that matched it. */
data class ProductMatch(
    val rule: ProductRule,
    val value: String,
)

/** The rules [product] matches, in rule order (each value at most once per rule). */
fun matchProductRules(
    rules: List<ProductRule>,
    product: Product,
): List<ProductMatch> =
    rules.flatMap { rule ->
        product.facts[rule.field]
            .orEmpty()
            .filter { canonicalTag(it) in rule.values }
            .distinctBy(::canonicalTag)
            .map { ProductMatch(rule, it) }
    }

private val NOT_TAG_CHARS = Regex("[^\\p{L}\\p{N}]+")

/**
 * A tag as Open Food Facts canonicalizes it: "en:Leaping bunny" -> "en:leaping-bunny". The API returns
 * tags the taxonomy does not know (often the case for cosmetics labels on Open Beauty Facts) as typed,
 * while the site's own search matches them in this form.
 */
fun canonicalTag(value: String): String {
    val lang = value.substringBefore(':', "")
    val name = value.substringAfter(':')
    val canonical = name.lowercase().replace(NOT_TAG_CHARS, "-").trim('-')
    return if (lang.isEmpty()) canonical else "${lang.lowercase()}:$canonical"
}

/** "en:palm-oil" -> "palm oil", "d" -> "D": a matched value as people read it. */
fun displayValue(value: String): String =
    when {
        value.length == 1 -> value.uppercase()
        value == "a-plus" -> "A+"
        else -> value.substringAfter(':').replace('-', ' ')
    }
