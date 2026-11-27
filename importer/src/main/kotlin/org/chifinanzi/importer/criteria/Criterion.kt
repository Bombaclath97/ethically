package org.chifinanzi.importer.criteria

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText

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
) {
    /** This criterion with its user-facing texts in [lang], falling back to English field by field. */
    fun localized(lang: String): Criterion {
        val t = translations[lang] ?: return this
        return copy(
            name = t.name ?: name,
            description = t.description ?: description,
            rules = rules.map { r -> t.reason?.let { r.copy(reason = it) } ?: r },
            glossary = glossary + t.glossary,
            note = t.note ?: note,
        )
    }
}

/** Translated user-facing texts of a [Criterion]; missing fields fall back to English. */
@Serializable
data class CriterionText(
    val name: String? = null,
    val description: String? = null,
    /** Replaces the reason of every rule. */
    val reason: String? = null,
    val glossary: Map<String, String> = emptyMap(),
    val note: String? = null,
)

@Serializable
data class Rule(
    /** What the rule looks at. */
    val match: Match,
    /** For [Match.INDUSTRY]: Wikidata QIDs, e.g. Q392933 "arms industry". For [Match.CLAIM]: list ids. */
    val values: List<String>,
    /** Also match subclasses of [values] (e.g. "firearms industry" under "arms industry"). */
    val subclasses: Boolean = true,
    val outcome: Outcome,
    /** Short human explanation shown in the "why" screen, e.g. "industry: arms or defence". */
    val reason: String,
) {
    val numericValues: Set<Long> get() = values.map { it.removePrefix("Q").toLong() }.toSet()
}

@Serializable
enum class Match {
    /** Wikidata P452 "industry". */
    @SerialName("industry")
    INDUSTRY,

    /** A sourced claim in `data/claims/` saying the company is listed in one of [Rule.values]. */
    @SerialName("claim")
    CLAIM,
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
            .listDirectoryEntries()
            .filter { it.extension in setOf("yaml", "yml") }
            .sorted()
            .map { Yaml.default.decodeFromString(Criterion.serializer(), it.readText()) }
    }
}
