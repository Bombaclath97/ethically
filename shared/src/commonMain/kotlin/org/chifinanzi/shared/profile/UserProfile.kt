package org.chifinanzi.shared.profile

/**
 * The criteria that matter to the user ("my ethical umbrella"). The DISABLED ones are stored, not the
 * enabled ones: a criterion added in a later version of the data is on by default.
 * Kept only on the device (see [ProfileStore]), never sent anywhere.
 */
data class UserProfile(
    val disabled: Set<String> = emptySet(),
) {
    fun isEnabled(criterion: String): Boolean = criterion !in disabled

    /** This profile with [criterion] turned on or off. */
    fun with(
        criterion: String,
        enabled: Boolean,
    ): UserProfile = copy(disabled = if (enabled) disabled - criterion else disabled + criterion)
}
