package org.chifinanzi.core.products

import org.chifinanzi.core.Outcome

/** A rule on the scanned product: [field] (from Open Food Facts) has one of [values]. */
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

/** The rules [product] matches, in rule order. */
fun matchProductRules(
    rules: List<ProductRule>,
    product: Product,
): List<ProductMatch> =
    rules.flatMap { rule ->
        product.facts[rule.field]
            .orEmpty()
            .filter { it in rule.values }
            .map { ProductMatch(rule, it) }
    }

/** "en:palm-oil" -> "palm oil", "d" -> "D": a matched value as people read it. */
fun displayValue(value: String): String =
    when {
        value.length == 1 -> value.uppercase()
        value == "a-plus" -> "A+"
        else -> value.substringAfter(':').replace('-', ' ')
    }
