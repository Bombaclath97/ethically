// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.profile

import io.github.bombaclath97.ethically.shared.model.CriterionResult
import io.github.bombaclath97.ethically.shared.model.Light

/** The one light summarizing every criterion, given what the user chose. */
enum class OverallState {
    /** At least one criterion the user chose is red. */
    RED,

    /** None of the user's criteria is red, but one they did not choose is: a heads-up. */
    YELLOW,

    /**
     * No red anywhere, and at least one of the user's criteria was actually checked. Most criteria look
     * for problems: this means "no concerns found", not a certification.
     */
    GREEN,

    /** None of the user's criteria had anything to look at (e.g. an unknown brand, a product without data). */
    NO_DATA,
}

data class Overall(
    val light: OverallState,
    /** The criteria the user chose, in the given order. */
    val mine: List<CriterionResult>,
    /** The criteria the user turned off, in the given order. */
    val others: List<CriterionResult>,
)

/** Sources were looked at: a green or red light, or "nothing found" (no data, but something was checked). */
private val CriterionResult.wasChecked: Boolean get() = light != Light.NO_DATA || checked != null

/** Summarizes [criteria] into one light, splitting them into those [profile] enables and the others. */
fun overallLight(
    criteria: List<CriterionResult>,
    profile: UserProfile,
): Overall {
    val (mine, others) = criteria.partition { profile.isEnabled(it.id, it.optIn) }
    val light =
        when {
            mine.any { it.light == Light.RED } -> OverallState.RED
            others.any { it.light == Light.RED } -> OverallState.YELLOW
            mine.any { it.wasChecked } -> OverallState.GREEN
            else -> OverallState.NO_DATA
        }
    return Overall(light, mine, others)
}
