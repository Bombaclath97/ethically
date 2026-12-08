package org.chifinanzi.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.model.CriterionInfo
import org.chifinanzi.shared.model.Scope
import org.chifinanzi.shared.profile.UserProfile
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.back
import org.chifinanzi.shared.resources.choices_summary
import org.chifinanzi.shared.resources.choose_criteria
import org.chifinanzi.shared.resources.profile_group
import org.chifinanzi.shared.resources.profile_intro
import org.chifinanzi.shared.resources.profile_product
import org.chifinanzi.shared.resources.your_choices
import org.jetbrains.compose.resources.stringResource

/**
 * Where the user chooses the criteria that matter to them: every criterion of the data (none is
 * hard-coded), grouped by what it judges, with a switch each. Changes go out through [onChange].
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
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← " + stringResource(Res.string.back)) }
        Text(stringResource(Res.string.your_choices), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(Res.string.profile_intro), style = MaterialTheme.typography.bodyMedium)
        for ((scope, title) in listOf(
            Scope.GROUP to Res.string.profile_group,
            Scope.PRODUCT to Res.string.profile_product,
        )) {
            val inScope = criteria.filter { it.scope == scope }
            if (inScope.isEmpty()) continue
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            inScope.forEach { c ->
                CriterionSwitch(
                    c,
                    profile.isEnabled(c.id, c.optIn),
                    language,
                ) { onChange(profile.with(c.id, it, c.optIn)) }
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
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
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
        Switch(checked = enabled, onCheckedChange = null)
    }
}

/** The "Your choices" entry of the settings: what it is for, and the way to the full list of criteria. */
@Composable
fun YourChoicesEntry(onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.choices_summary), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = onOpen) { Text(stringResource(Res.string.choose_criteria) + " →") }
    }
}
