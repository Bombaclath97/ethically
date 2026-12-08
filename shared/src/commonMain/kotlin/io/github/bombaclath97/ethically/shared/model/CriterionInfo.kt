// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.model

/** A criterion as the user sees it when choosing which ones matter to them: what it is, not a verdict. */
data class CriterionInfo(
    val id: String,
    val name: LocalizedText,
    val scope: Scope,
    /** What the criterion looks for; null when the data has no description (e.g. the samples). */
    val description: LocalizedText? = null,
    /** Off unless the user turns it on (see [CriterionResult.optIn]). */
    val optIn: Boolean = false,
)
