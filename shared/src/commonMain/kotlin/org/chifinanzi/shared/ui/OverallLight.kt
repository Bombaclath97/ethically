package org.chifinanzi.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.model.CriterionResult
import org.chifinanzi.shared.model.Scope
import org.chifinanzi.shared.profile.OverallState
import org.chifinanzi.shared.profile.UserProfile
import org.chifinanzi.shared.profile.overallLight
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.outside_choices
import org.chifinanzi.shared.resources.overall_green
import org.chifinanzi.shared.resources.overall_green_hint
import org.chifinanzi.shared.resources.overall_hide
import org.chifinanzi.shared.resources.overall_no_data
import org.chifinanzi.shared.resources.overall_red
import org.chifinanzi.shared.resources.overall_show
import org.chifinanzi.shared.resources.overall_yellow
import org.chifinanzi.shared.resources.section_group
import org.chifinanzi.shared.resources.section_product
import org.chifinanzi.shared.resources.your_choices
import org.jetbrains.compose.resources.stringResource

private val OverallRed = Color(0xFFC62828)
private val OverallYellow = Color(0xFFF9A825)
private val OverallGreen = Color(0xFF2E7D32)
private val OverallGrey = Color(0xFF9E9E9E)

/**
 * One light summarizing [criteria] for the user's [profile] (see [overallLight]), always with its meaning
 * written out. Tapping it shows each criterion, drawn by [criterionCard]: the user's choices first, then
 * the others under "Outside your choices".
 */
@Composable
fun OverallLight(
    criteria: List<CriterionResult>,
    profile: UserProfile,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    criterionCard: @Composable (CriterionResult) -> Unit,
) {
    val overall = overallLight(criteria, profile)
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = criteria.isNotEmpty(),
                    onClickLabel = stringResource(if (expanded) Res.string.overall_hide else Res.string.overall_show),
                    role = Role.Button,
                ) { expanded = !expanded },
        ) {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(Modifier.size(40.dp).background(overall.light.color, CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Never color alone: the state is always written out too.
                    Text(overall.light.label(), style = MaterialTheme.typography.titleLarge)
                    if (overall.light == OverallState.GREEN) {
                        Text(stringResource(Res.string.overall_green_hint), style = MaterialTheme.typography.bodySmall)
                    }
                    if (criteria.isNotEmpty()) {
                        Text(
                            stringResource(if (expanded) Res.string.overall_hide else Res.string.overall_show) +
                                if (expanded) " ▴" else " ▾",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        if (expanded) {
            // The heading "Your choices" only makes sense next to "Outside your choices".
            if (overall.others.isNotEmpty() && overall.mine.isNotEmpty()) {
                Text(stringResource(Res.string.your_choices), style = MaterialTheme.typography.titleLarge)
            }
            CriteriaByScope(overall.mine, criterionCard)
            if (overall.others.isNotEmpty()) {
                Text(stringResource(Res.string.outside_choices), style = MaterialTheme.typography.titleLarge)
                CriteriaByScope(overall.others, criterionCard)
            }
        }
    }
}

/** The product's criteria, then the group's, each red first. */
@Composable
private fun CriteriaByScope(
    criteria: List<CriterionResult>,
    criterionCard: @Composable (CriterionResult) -> Unit,
) {
    for ((scope, title) in listOf(
        Scope.PRODUCT to Res.string.section_product,
        Scope.GROUP to Res.string.section_group,
    )) {
        val results = criteria.filter { it.scope == scope }
        if (results.isEmpty()) continue
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        results.sortedBy { it.light.ordinal }.forEach { criterionCard(it) }
    }
}

private val OverallState.color: Color
    get() =
        when (this) {
            OverallState.RED -> OverallRed
            OverallState.YELLOW -> OverallYellow
            OverallState.GREEN -> OverallGreen
            OverallState.NO_DATA -> OverallGrey
        }

@Composable
private fun OverallState.label(): String =
    stringResource(
        when (this) {
            OverallState.RED -> Res.string.overall_red
            OverallState.YELLOW -> Res.string.overall_yellow
            OverallState.GREEN -> Res.string.overall_green
            OverallState.NO_DATA -> Res.string.overall_no_data
        },
    )
