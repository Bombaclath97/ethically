// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.model.CriterionInfo
import io.github.bombaclath97.ethically.shared.profile.UserProfile
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.info_green
import io.github.bombaclath97.ethically.shared.resources.info_grey
import io.github.bombaclath97.ethically.shared.resources.info_red
import io.github.bombaclath97.ethically.shared.resources.info_yellow
import io.github.bombaclath97.ethically.shared.resources.light_name_green
import io.github.bombaclath97.ethically.shared.resources.light_name_grey
import io.github.bombaclath97.ethically.shared.resources.light_name_red
import io.github.bombaclath97.ethically.shared.resources.light_name_yellow
import io.github.bombaclath97.ethically.shared.resources.onb1_text
import io.github.bombaclath97.ethically.shared.resources.onb1_title
import io.github.bombaclath97.ethically.shared.resources.onb2_text
import io.github.bombaclath97.ethically.shared.resources.onb2_title
import io.github.bombaclath97.ethically.shared.resources.onb3_text
import io.github.bombaclath97.ethically.shared.resources.onb3_title
import io.github.bombaclath97.ethically.shared.resources.onb_next
import io.github.bombaclath97.ethically.shared.resources.onb_offline
import io.github.bombaclath97.ethically.shared.resources.onb_page
import io.github.bombaclath97.ethically.shared.resources.onb_private
import io.github.bombaclath97.ethically.shared.resources.onb_skip
import io.github.bombaclath97.ethically.shared.resources.onb_sources
import io.github.bombaclath97.ethically.shared.resources.onb_start
import io.github.bombaclath97.ethically.shared.ui.theme.AppIcons
import io.github.bombaclath97.ethically.shared.ui.theme.LightLevel
import io.github.bombaclath97.ethically.shared.ui.theme.Lime
import io.github.bombaclath97.ethically.shared.ui.theme.VioletRaised
import org.jetbrains.compose.resources.stringResource

private const val PAGES = 3
private val Dot = 8.dp
private val DotActive = 24.dp
private val FeatureIcon = 40.dp
private val ButtonHeight = 56.dp

/**
 * The first launch: what the app does, what the lights mean, and the user's choices. "Skip" or "Start" both
 * end it through [onDone]; the choices made on the way go out through [onChange] as they change.
 */
@Composable
fun WelcomeScreen(
    criteria: List<CriterionInfo>,
    profile: UserProfile,
    language: String,
    onChange: (UserProfile) -> Unit,
    onDone: () -> Unit,
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
            if (page < PAGES - 1) TextButton(onClick = onDone) { Text(stringResource(Res.string.onb_skip)) }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            when (page) {
                0 -> AboutPage()
                1 -> LightsPage()
                else -> ChoicesPage(criteria, profile, language, onChange)
            }
        }
        Column(
            Modifier.padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PageDots(page)
            Button(
                onClick = { if (page < PAGES - 1) page++ else onDone() },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
            ) {
                Text(
                    stringResource(if (page < PAGES - 1) Res.string.onb_next else Res.string.onb_start),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun AboutPage() {
    Wordmark(Modifier.padding(top = 24.dp))
    PageTitle(stringResource(Res.string.onb1_title), stringResource(Res.string.onb1_text))
    Feature(AppIcons.Scan, stringResource(Res.string.onb_offline))
    Feature(AppIcons.External, stringResource(Res.string.onb_sources))
    Feature(AppIcons.Check, stringResource(Res.string.onb_private))
}

@Composable
private fun LightsPage() {
    PageTitle(stringResource(Res.string.onb2_title), stringResource(Res.string.onb2_text))
    Block {
        LegendRow(LightLevel.CONCERN, Res.string.light_name_red, Res.string.info_red)
        LegendRow(LightLevel.CAUTION, Res.string.light_name_yellow, Res.string.info_yellow)
        LegendRow(LightLevel.POSITIVE, Res.string.light_name_green, Res.string.info_green)
        LegendRow(LightLevel.NO_DATA, Res.string.light_name_grey, Res.string.info_grey)
    }
}

@Composable
private fun ChoicesPage(
    criteria: List<CriterionInfo>,
    profile: UserProfile,
    language: String,
    onChange: (UserProfile) -> Unit,
) {
    PageTitle(stringResource(Res.string.onb3_title), stringResource(Res.string.onb3_text))
    ChoicesList(criteria, profile, language, onChange)
    Spacer(Modifier.size(8.dp))
}

@Composable
private fun PageTitle(
    title: String,
    text: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.displayMedium)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Feature(
    icon: ImageVector,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(FeatureIcon).background(VioletRaised, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Lime, modifier = Modifier.size(22.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Where the user is among the pages: the current one is a longer lime pill. */
@Composable
private fun PageDots(page: Int) {
    val description = stringResource(Res.string.onb_page, page + 1, PAGES)
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(PAGES) { i ->
            Box(
                Modifier
                    .size(width = if (i == page) DotActive else Dot, height = Dot)
                    .background(if (i == page) Lime else VioletRaised, CircleShape),
            )
        }
    }
}
