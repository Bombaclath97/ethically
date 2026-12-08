// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.model.CriterionInfo
import io.github.bombaclath97.ethically.shared.profile.UserProfile
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.choices_intro
import io.github.bombaclath97.ethically.shared.resources.theme_animals
import io.github.bombaclath97.ethically.shared.resources.theme_other
import io.github.bombaclath97.ethically.shared.resources.theme_people
import io.github.bombaclath97.ethically.shared.resources.theme_planet
import io.github.bombaclath97.ethically.shared.resources.your_choices
import io.github.bombaclath97.ethically.shared.ui.theme.Ink
import io.github.bombaclath97.ethically.shared.ui.theme.Lime
import io.github.bombaclath97.ethically.shared.ui.theme.MutedText
import io.github.bombaclath97.ethically.shared.ui.theme.VioletMuted
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Which theme each criterion of the data belongs to, by id: the user thinks in themes (people, planet,
 * animals), not in sources. A criterion not listed here goes under "Other".
 */
private val THEMES: List<Pair<StringResource, Set<String>>> =
    listOf(
        Res.string.theme_people to setOf("human-rights", "forced-labour", "occupation", "weapons", "boycott-calls"),
        Res.string.theme_planet to setOf("fossil-fuels", "green-score", "palm-oil", "labels"),
        Res.string.theme_animals to
            setOf("animal-testing", "cruelty-free", "cruelty-free-label", "fur-free", "vegan", "tobacco"),
    )

/**
 * Where the user chooses the criteria that matter to them: every criterion of the data (none is
 * hard-coded), grouped by theme, with a switch each. Changes go out through [onChange].
 */
@Composable
@Suppress("LongParameterList")
fun ProfileSettings(
    criteria: List<CriterionInfo>,
    profile: UserProfile,
    language: String,
    onChange: (UserProfile) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackBar(title = stringResource(Res.string.your_choices), onBack = onBack)
        Column(
            Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(Res.string.choices_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChoicesList(criteria, profile, language, onChange)
        }
    }
}

/** Every criterion of the data, grouped by theme, with a switch each (also used by the welcome screens). */
@Composable
internal fun ChoicesList(
    criteria: List<CriterionInfo>,
    profile: UserProfile,
    language: String,
    onChange: (UserProfile) -> Unit,
) {
    val known = THEMES.flatMap { it.second }.toSet()
    val groups = THEMES + (Res.string.theme_other to criteria.map { it.id }.filterNot { it in known }.toSet())
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        for ((title, ids) in groups) {
            val inGroup = criteria.filter { it.id in ids }
            if (inGroup.isEmpty()) continue
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Kicker(stringResource(title))
                Block {
                    inGroup.forEachIndexed { i, c ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        CriterionSwitch(c, profile.isEnabled(c.id, c.optIn), language) {
                            onChange(profile.with(c.id, it, c.optIn))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CriterionSwitch(
    criterion: CriterionInfo,
    enabled: Boolean,
    language: String,
    onToggle: (Boolean) -> Unit,
) {
    // The whole row toggles, and is read out as one switch with the criterion's name.
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = enabled, role = Role.Switch, onValueChange = onToggle)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(criterion.name.get(language), style = MaterialTheme.typography.titleMedium)
            criterion.description?.let {
                Text(
                    it.get(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = enabled,
            onCheckedChange = null,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = Lime,
                    checkedThumbColor = Ink,
                    uncheckedTrackColor = VioletMuted,
                    uncheckedThumbColor = MutedText,
                    uncheckedBorderColor = VioletMuted,
                ),
        )
    }
}
