// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.claims

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.walk

/**
 * A sourced fact about a company that is not (yet) on Wikidata, kept in `data/claims/<criterion>/`.
 * Facts only: "listed in the OHCHR database, 2025 edition, activities (e), (g)". What that means is
 * decided by the criteria in `data/criteria/`.
 */
@Serializable
data class Claim(
    val id: String,
    /** Wikidata QID of the company, or null when it could not be identified (shown for review). */
    val subject: String? = null,
    /** The name exactly as in the source. */
    @SerialName("subject_name") val subjectName: String,
    /** How [subject] was found: a reviewer should double-check the weaker methods. */
    @SerialName("subject_match") val subjectMatch: SubjectMatch,
    val fact: Fact,
    val evidence: List<ClaimEvidence>,
    /** ISO date of the source (e.g. publication of the report). */
    val observed: String,
) {
    val numericSubject: Long? get() = subject?.removePrefix("Q")?.toLongOrNull()
}

@Serializable
data class Fact(
    /** For now only "listed_in": the company appears in [list]. */
    val type: String,
    val list: String,
    val edition: Int,
    /** Codes of the listed activities, e.g. ["e", "g"]. */
    val activities: List<String> = emptyList(),
    @SerialName("home_state") val homeState: String? = null,
    /**
     * OHCHR, from 2026: type of involvement in adverse impact on the right to self-determination
     * ("Contribution", "Direct linkage").
     */
    val involvement: String? = null,
)

@Serializable
data class ClaimEvidence(
    val url: String,
    val archive: String? = null,
    val note: String? = null,
)

@Serializable
enum class SubjectMatch {
    /** The source gives the Wikidata QID directly ({{ill|...|qid=Q123}}): unambiguous. */
    @SerialName("qid-in-source")
    QID_IN_SOURCE,

    /** The source links the English Wikipedia article: unambiguous. */
    @SerialName("enwiki-link")
    ENWIKI_LINK,

    /**
     * The source links an English Wikipedia article whose title shares no word with the listed name
     * (e.g. "Amot Investments Ltd." linked to "Energix Renewable Energies"): to review.
     */
    @SerialName("enwiki-link-uncertain")
    ENWIKI_LINK_UNCERTAIN,

    /** The source links the Hebrew Wikipedia article: unambiguous. */
    @SerialName("hewiki-link")
    HEWIKI_LINK,

    /** Matched by name against Wikidata, single candidate: to review. */
    @SerialName("name")
    NAME,

    /** Not identified. */
    @SerialName("none")
    NONE,
}

val claimListSerializer = ListSerializer(Claim.serializer())

object ClaimLoader {
    /** Every claim under [dir] (recursively, `*.yaml`). */
    fun load(dir: Path): List<Claim> {
        if (!dir.exists()) return emptyList()
        return dir
            .walk()
            .filter { it.isRegularFile() && it.extension in setOf("yaml", "yml") }
            .sorted()
            .flatMap { Yaml.default.decodeFromString(claimListSerializer, it.readText()) }
            .toList()
    }

    /** Claims indexed by numeric subject QID (claims without subject are left out). */
    fun bySubject(claims: List<Claim>): Map<Long, List<Claim>> =
        claims.mapNotNull { c -> c.numericSubject?.let { it to c } }.groupBy({ it.first }, { it.second })
}
