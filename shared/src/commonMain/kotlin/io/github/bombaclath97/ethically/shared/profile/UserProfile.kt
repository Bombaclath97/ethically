// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.profile

/**
 * The criteria that matter to the user ("my ethical umbrella"). Criteria are on by default and the
 * DISABLED ones are stored, so a criterion added in a later version of the data is on. Opt-in criteria
 * (personal choices such as vegan) are off by default: for those the ones the user turned ON are stored.
 * Kept only on the device (see [ProfileStore]), never sent anywhere.
 */
data class UserProfile(
    val disabled: Set<String> = emptySet(),
    val optedIn: Set<String> = emptySet(),
) {
    fun isEnabled(
        criterion: String,
        optIn: Boolean = false,
    ): Boolean = if (optIn) criterion in optedIn else criterion !in disabled

    /** This profile with [criterion] turned on or off. */
    fun with(
        criterion: String,
        enabled: Boolean,
        optIn: Boolean = false,
    ): UserProfile =
        if (optIn) {
            copy(optedIn = if (enabled) optedIn + criterion else optedIn - criterion)
        } else {
            copy(disabled = if (enabled) disabled - criterion else disabled + criterion)
        }
}
