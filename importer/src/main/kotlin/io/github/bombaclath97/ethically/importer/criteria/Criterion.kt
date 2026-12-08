// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.criteria

import com.charleskorn.kaml.Yaml
import io.github.bombaclath97.ethically.core.AppDatabase
import io.github.bombaclath97.ethically.core.chainFor
import io.github.bombaclath97.ethically.core.products.canonicalTag
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.walk

/**
 * An ethical criterion, defined as data in `data/criteria/` (one YAML file each): what makes it fire
 * and what it means. The interpretation lives here, versioned and reviewed like code; the facts it
 * reads (e.g. a company's industry) come from Wikidata.
 */
@Serializable
data class Criterion(
    val id: String,
    val name: String,
    val description: String,
    val rules: List<Rule>,
    /** Meaning of codes found in the facts, e.g. OHCHR activity "e" -> "services to settlements". */
    val glossary: Map<String, String> = emptyMap(),
    /** Shown with every verdict of this criterion (e.g. the source's own caveat). */
    val note: String? = null,
    /** User-facing texts in other languages, by language code ("it", ...). English is the default. */
    val translations: Map<String, CriterionText> = emptyMap(),
    /** What is judged: the group controlling the brand (default), the brand alone, its owners, or the product. */
    val scope: Scope = Scope.GROUP,
    /** The sources looked at, shown when nothing is found ("nothing found" is not "no data"). */
    val checked: String? = null,
    /**
     * The Open *Facts databases (e.g. "openbeautyfacts") of the scanned products this criterion is shown for,
     * empty for all. For product criteria the rules only apply there; for the others, the criterion is hidden
     * when a product from another database is scanned (a cosmetics criterion on a food product), and still
     * shown when searching by name.
     */
    val databases: List<String> = emptyList(),
    /**
     * Off unless the user turns it on: for personal choices that would otherwise make the overall light red
     * for everyone (e.g. vegan on every dairy product). Shown under "outside your choices" while off.
     */
    @SerialName("opt_in") val optIn: Boolean = false,
) {
    init {
        require(rules.all { (it.match == Match.PRODUCT) == (scope == Scope.PRODUCT) }) {
            "$id: product rules go in product criteria, and only there"
        }
    }

    /** The companies of [chain] (the brand first) whose facts count for this criterion. */
    fun <T> judged(chain: List<T>): List<T> = chainFor(scope.dbName, chain)

    /** This criterion with its user-facing texts in [lang], falling back to English field by field. */
    fun localized(lang: String): Criterion {
        val t = translations[lang] ?: return this
        return copy(
            name = t.name ?: name,
            description = t.description ?: description,
            rules = rules.mapIndexed { i, r -> (t.reasons.getOrNull(i) ?: t.reason)?.let { r.copy(reason = it) } ?: r },
            glossary = glossary + t.glossary,
            note = t.note ?: note,
            checked = t.checked ?: checked,
        )
    }
}

/** Translated user-facing texts of a [Criterion]; missing fields fall back to English. */
@Serializable
data class CriterionText(
    val name: String? = null,
    val description: String? = null,
    /** Replaces the reason of every rule (for criteria with one rule, or one reason for all). */
    val reason: String? = null,
    /** Replaces the reason of each rule, in rule order; wins over [reason]. */
    val reasons: List<String> = emptyList(),
    val glossary: Map<String, String> = emptyMap(),
    val note: String? = null,
    val checked: String? = null,
)

/** Which companies of the control chain a criterion looks at; [dbName] is its `AppDatabase.SCOPE_*` value. */
@Serializable
enum class Scope(
    val dbName: String,
) {
    /** The brand and every company controlling it: a fact about a controller applies to its brands. */
    @SerialName("group")
    GROUP(AppDatabase.SCOPE_GROUP),

    /** The brand alone, e.g. its certification: a parent's certification says nothing about the brand. */
    @SerialName("brand")
    BRAND(AppDatabase.SCOPE_BRAND),

    /** Only the companies controlling the brand, e.g. a parent company's policy. */
    @SerialName("owners")
    OWNERS(AppDatabase.SCOPE_OWNERS),

    /** The scanned product itself (product rules, judged by the app). */
    @SerialName("product")
    PRODUCT(AppDatabase.SCOPE_PRODUCT),
}

@Serializable
data class Rule(
    /** What the rule looks at. */
    val match: Match,
    /**
     * For [Match.INDUSTRY]: Wikidata QIDs, e.g. Q392933 "arms industry". For [Match.CLAIM]: list ids.
     * For [Match.PRODUCT]: values of the product [field], e.g. "en:palm-oil".
     */
    val values: List<String>,
    /** Also match subclasses of [values] (e.g. "firearms industry" under "arms industry"). */
    val subclasses: Boolean = true,
    val outcome: Outcome,
    /** Short human explanation shown in the "why" screen, e.g. "industry: arms or defence". */
    val reason: String,
    /** For [Match.CLAIM]: only claims with one of these activity codes (empty: any). */
    val activities: List<String> = emptyList(),
    /** For [Match.PRODUCT]: the Open Food Facts field, e.g. "ingredients_analysis_tags". */
    val field: String? = null,
) {
    val numericValues: Set<Long> get() = values.map { it.removePrefix("Q").toLong() }.toSet()

    init {
        require((match == Match.PRODUCT) == (field != null)) { "field is for product rules, and they need one" }
        // The app compares product values in canonical form ("en:Leaping bunny" -> "en:leaping-bunny").
        require(match != Match.PRODUCT || values.all { it == canonicalTag(it) }) {
            "product rule values must be canonical tags: $values"
        }
    }
}

@Serializable
enum class Match {
    /** Wikidata P452 "industry". */
    @SerialName("industry")
    INDUSTRY,

    /** A sourced claim in `data/claims/` saying the company is listed in one of [Rule.values]. */
    @SerialName("claim")
    CLAIM,

    /** A field of the scanned product on Open Food Facts (evaluated by the app, on the product). */
    @SerialName("product")
    PRODUCT,
}

@Serializable
enum class Outcome {
    @SerialName("negative")
    NEGATIVE,

    @SerialName("positive")
    POSITIVE,
}

object CriterionLoader {
    fun load(dir: Path): List<Criterion> {
        if (!dir.exists()) return emptyList()
        return dir
            .walk()
            .filter { it.isRegularFile() && it.extension in setOf("yaml", "yml") }
            .sorted()
            .map { Yaml.default.decodeFromString(Criterion.serializer(), it.readText()) }
            .toList()
    }
}
