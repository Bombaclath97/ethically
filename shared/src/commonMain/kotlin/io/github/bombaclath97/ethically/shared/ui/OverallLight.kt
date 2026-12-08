// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.model.CriterionResult
import io.github.bombaclath97.ethically.shared.model.Finding
import io.github.bombaclath97.ethically.shared.model.Light
import io.github.bombaclath97.ethically.shared.profile.Overall
import io.github.bombaclath97.ethically.shared.profile.OverallState
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.checked_label
import io.github.bombaclath97.ethically.shared.resources.light_green
import io.github.bombaclath97.ethically.shared.resources.light_no_data
import io.github.bombaclath97.ethically.shared.resources.light_none_found
import io.github.bombaclath97.ethically.shared.resources.light_red
import io.github.bombaclath97.ethically.shared.resources.outside_choices
import io.github.bombaclath97.ethically.shared.resources.overall_green_hint
import io.github.bombaclath97.ethically.shared.resources.overall_no_data
import io.github.bombaclath97.ethically.shared.resources.result_among
import io.github.bombaclath97.ethically.shared.resources.result_green_sub
import io.github.bombaclath97.ethically.shared.resources.result_nodata_sub
import io.github.bombaclath97.ethically.shared.resources.result_none
import io.github.bombaclath97.ethically.shared.resources.result_problems
import io.github.bombaclath97.ethically.shared.resources.result_yellow_sub
import io.github.bombaclath97.ethically.shared.resources.source
import io.github.bombaclath97.ethically.shared.resources.your_choices
import io.github.bombaclath97.ethically.shared.ui.theme.LightBadge
import io.github.bombaclath97.ethically.shared.ui.theme.LightLevel
import io.github.bombaclath97.ethically.shared.ui.theme.glyph
import io.github.bombaclath97.ethically.shared.ui.theme.tone
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val HeadlineBadge = 64.dp
private val CardBadge = 28.dp
private val ChipIcon = 14.dp
private const val CHIP_ALPHA = 0.07f

/** The theme's light for an overall state. */
internal val OverallState.level: LightLevel
    get() =
        when (this) {
            OverallState.RED -> LightLevel.CONCERN
            OverallState.YELLOW -> LightLevel.CAUTION
            OverallState.GREEN -> LightLevel.POSITIVE
            OverallState.NO_DATA -> LightLevel.NO_DATA
        }

/** The traffic light of a criterion: "nothing found" (sources looked at) is not "no data". */
internal fun CriterionResult.level(): LightLevel =
    when (light) {
        Light.RED -> LightLevel.CONCERN
        Light.GREEN -> LightLevel.POSITIVE
        Light.NO_DATA -> if (checked != null) LightLevel.NOTHING_FOUND else LightLevel.NO_DATA
    }

/** The big light at the top of a result, with what it means in words (never color alone). */
@Composable
internal fun ResultHeadline(overall: Overall) {
    val reds = overall.mine.count { it.light == Light.RED }
    val (title, sub) =
        when (overall.light) {
            OverallState.RED ->
                pluralStringResource(Res.plurals.result_problems, reds, reds) to stringResource(Res.string.result_among)
            OverallState.YELLOW ->
                stringResource(Res.string.result_none) to
                    stringResource(Res.string.result_yellow_sub)
            OverallState.GREEN -> stringResource(Res.string.result_none) to stringResource(Res.string.result_green_sub)
            OverallState.NO_DATA ->
                stringResource(Res.string.overall_no_data) to stringResource(Res.string.result_nodata_sub)
        }
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LightBadge(overall.light.level, size = HeadlineBadge)
        Column {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(sub, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The criteria: the user's choices first, then the others. Problems are cards with their facts and sources;
 * the rest are small chips, tap one for what was checked.
 */
@Composable
internal fun CriteriaSections(
    overall: Overall,
    language: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (overall.mine.isNotEmpty()) {
            CriteriaGroup(stringResource(Res.string.your_choices), overall.mine, LightLevel.CONCERN, language)
        }
        if (overall.light == OverallState.GREEN) {
            Text(
                stringResource(Res.string.overall_green_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (overall.others.isNotEmpty()) {
            CriteriaGroup(stringResource(Res.string.outside_choices), overall.others, LightLevel.CAUTION, language)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CriteriaGroup(
    title: String,
    criteria: List<CriterionResult>,
    /** How a red criterion shows here: red among the user's choices, amber outside them. */
    problemLevel: LightLevel,
    language: String,
) {
    val (problems, rest) = criteria.partition { it.light == Light.RED }
    var selected by rememberSaveable(title) { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Kicker(title)
        problems.forEach { ProblemCard(it, problemLevel, language) }
        if (rest.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rest.forEach { c ->
                    CriterionChip(c, language, selected == c.id) { selected = if (selected == c.id) null else c.id }
                }
            }
            rest.firstOrNull { it.id == selected }?.let { CriterionDetail(it, language) }
        }
    }
}

@Composable
private fun ProblemCard(
    result: CriterionResult,
    level: LightLevel,
    language: String,
) {
    Surface(shape = MaterialTheme.shapes.medium, color = level.tone().container, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LightBadge(level, size = CardBadge)
                Column(Modifier.weight(1f)) {
                    Text(result.name.get(language), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(Res.string.light_red),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            result.findings.forEach { FindingRow(it, language) }
            result.note?.let {
                Text(
                    it.get(language),
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A criterion without problems: its name and a small glyph. Selecting it shows what was checked. */
@Composable
private fun CriterionChip(
    result: CriterionResult,
    language: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val level = result.level()
    // A positive fact (e.g. certified, listed as fur-free) stands out: green chip. "Looked, found nothing" stays
    // quiet: neutral chip, muted check. The difference is also in the label read out (lightLabel).
    val positive = level == LightLevel.POSITIVE
    val background =
        when {
            selected -> MaterialTheme.colorScheme.surfaceContainerHighest
            positive -> level.tone().container
            else -> Color.White.copy(alpha = CHIP_ALPHA)
        }
    Row(
        Modifier
            .background(background, CircleShape)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            level.glyph,
            contentDescription = lightLabel(level),
            tint = if (positive) level.tone().strong else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ChipIcon),
        )
        Text(result.name.get(language), style = MaterialTheme.typography.titleSmall)
    }
}

/** What was looked at for a criterion with no problem. */
@Composable
private fun CriterionDetail(
    result: CriterionResult,
    language: String,
) {
    Block {
        Text(result.name.get(language), style = MaterialTheme.typography.titleMedium)
        Text(
            lightLabel(result.level()),
            style = MaterialTheme.typography.labelLarge,
            color = result.level().tone().strong,
        )
        result.findings.forEach { FindingRow(it, language) }
        result.checked?.let {
            Text(
                stringResource(Res.string.checked_label, it.get(language)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FindingRow(
    finding: Finding,
    language: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(finding.company.name, style = MaterialTheme.typography.titleSmall)
        Text(finding.reason.get(language), style = MaterialTheme.typography.bodyMedium)
        finding.detail.get(language).takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinkButton(stringResource(Res.string.source), finding.sourceUrl)
    }
}

@Composable
internal fun lightLabel(level: LightLevel): String =
    stringResource(
        when (level) {
            LightLevel.CONCERN -> Res.string.light_red
            LightLevel.POSITIVE -> Res.string.light_green
            LightLevel.NOTHING_FOUND -> Res.string.light_none_found
            // CAUTION is not a per-criterion state.
            LightLevel.NO_DATA, LightLevel.CAUTION -> Res.string.light_no_data
        },
    )
