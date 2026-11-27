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
)

@Serializable
data class Rule(
    /** What the rule looks at. */
    val match: Match,
    /** Wikidata QIDs to look for, e.g. Q392933 "arms industry". */
    val values: List<String>,
    /** Also match subclasses of [values] (e.g. "firearms industry" under "arms industry"). */
    val subclasses: Boolean = true,
    val outcome: Outcome,
    /** Short human explanation shown in the "why" screen, e.g. "settore: industria degli armamenti". */
    val reason: String,
) {
    val numericValues: Set<Long> get() = values.map { it.removePrefix("Q").toLong() }.toSet()
}

@Serializable
enum class Match {
    /** Wikidata P452 "industry". */
    @SerialName("industry")
    INDUSTRY,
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
