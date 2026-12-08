// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.choices_count
import io.github.bombaclath97.ethically.shared.resources.data_intro
import io.github.bombaclath97.ethically.shared.resources.data_sample
import io.github.bombaclath97.ethically.shared.resources.data_updated
import io.github.bombaclath97.ethically.shared.resources.info_green
import io.github.bombaclath97.ethically.shared.resources.info_grey
import io.github.bombaclath97.ethically.shared.resources.info_licences
import io.github.bombaclath97.ethically.shared.resources.info_licences_text
import io.github.bombaclath97.ethically.shared.resources.info_lights
import io.github.bombaclath97.ethically.shared.resources.info_privacy
import io.github.bombaclath97.ethically.shared.resources.info_privacy_text
import io.github.bombaclath97.ethically.shared.resources.info_red
import io.github.bombaclath97.ethically.shared.resources.info_title
import io.github.bombaclath97.ethically.shared.resources.info_yellow
import io.github.bombaclath97.ethically.shared.resources.language_auto
import io.github.bombaclath97.ethically.shared.resources.language_auto_desc
import io.github.bombaclath97.ethically.shared.resources.language_system_desc
import io.github.bombaclath97.ethically.shared.resources.light_name_green
import io.github.bombaclath97.ethically.shared.resources.light_name_grey
import io.github.bombaclath97.ethically.shared.resources.light_name_red
import io.github.bombaclath97.ethically.shared.resources.light_name_yellow
import io.github.bombaclath97.ethically.shared.resources.report_error
import io.github.bombaclath97.ethically.shared.resources.settings
import io.github.bombaclath97.ethically.shared.resources.settings_data
import io.github.bombaclath97.ethically.shared.resources.settings_language
import io.github.bombaclath97.ethically.shared.resources.source_code
import io.github.bombaclath97.ethically.shared.resources.source_community
import io.github.bombaclath97.ethically.shared.resources.source_community_name
import io.github.bombaclath97.ethically.shared.resources.source_nbim
import io.github.bombaclath97.ethically.shared.resources.source_nbim_license
import io.github.bombaclath97.ethically.shared.resources.source_off
import io.github.bombaclath97.ethically.shared.resources.source_wikidata
import io.github.bombaclath97.ethically.shared.resources.your_choices
import io.github.bombaclath97.ethically.shared.ui.theme.AppIcons
import io.github.bombaclath97.ethically.shared.ui.theme.Ink
import io.github.bombaclath97.ethically.shared.ui.theme.LightBadge
import io.github.bombaclath97.ethically.shared.ui.theme.LightLevel
import io.github.bombaclath97.ethically.shared.ui.theme.Lime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Where the code lives. Placeholder until the project has its public home. */
const val REPO_URL = "https://github.com/Bombaclath97/ethically"

private const val AGPL_URL = "https://www.gnu.org/licenses/agpl-3.0.html"
private const val WIKIDATA_URL = "https://www.wikidata.org"
private const val NBIM_URL = "https://www.nbim.no/en/responsible-investment/ethical-exclusions/exclusion-of-companies/"
private const val OFF_URL = "https://world.openfoodfacts.org"
private const val COMMUNITY_URL = "$REPO_URL/tree/main/data"
private const val ISSUES_URL = "$REPO_URL/issues"

private val Gap = 14.dp
private val RowIcon = 18.dp
private val LegendBadge = 22.dp

/**
 * Lets the user pick the app's language, where the platform allows it. [current] is a language tag
 * ("it", "en"), or null when the app follows the phone.
 */
interface AppLanguage {
    val current: String?

    fun set(tag: String?)
}

/** The languages the app is translated into, by tag, with their own names. */
private val LANGUAGES = listOf("it" to "Italiano", "en" to "English")

/** Settings: only the user's choices and the language. Everything else is in [InfoScreen]. */
@Composable
fun SettingsScreen(
    enabledChoices: Int,
    totalChoices: Int,
    appLanguage: AppLanguage?,
    onChoices: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        BackBar(title = stringResource(Res.string.settings), onBack = onBack)
        Column(Modifier.padding(horizontal = ScreenPadding), verticalArrangement = Arrangement.spacedBy(Gap)) {
            Surface(
                onClick = onChoices,
                color = Lime,
                contentColor = Ink,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.your_choices), style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(Res.string.choices_count, enabledChoices, totalChoices),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Icon(AppIcons.Forward, contentDescription = null)
                }
            }
            Block {
                Text(stringResource(Res.string.settings_language), style = MaterialTheme.typography.titleLarge)
                if (appLanguage == null) {
                    Text(stringResource(Res.string.language_system_desc), style = MaterialTheme.typography.bodyMedium)
                } else {
                    LanguagePicker(appLanguage)
                }
            }
        }
    }
}

@Composable
private fun LanguagePicker(appLanguage: AppLanguage) {
    val options = listOf(null to stringResource(Res.string.language_auto)) + LANGUAGES
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (tag, name) ->
            SegmentedButton(
                selected = appLanguage.current == tag,
                onClick = { appLanguage.set(tag) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = Lime,
                        activeContentColor = Ink,
                        inactiveContainerColor = MaterialTheme.colorScheme.background,
                    ),
                icon = {},
            ) { Text(name, maxLines = 1) }
        }
    }
    Text(
        stringResource(Res.string.language_auto_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The "?" of the home screen: what the lights mean, where the data comes from, privacy, licences. */
@Composable
fun InfoScreen(
    builtAt: String?,
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        BackBar(title = stringResource(Res.string.info_title), onBack = onBack)
        Column(
            Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Block {
                Text(stringResource(Res.string.info_lights), style = MaterialTheme.typography.titleLarge)
                LegendRow(LightLevel.CONCERN, Res.string.light_name_red, Res.string.info_red)
                LegendRow(LightLevel.CAUTION, Res.string.light_name_yellow, Res.string.info_yellow)
                LegendRow(LightLevel.POSITIVE, Res.string.light_name_green, Res.string.info_green)
                LegendRow(LightLevel.NO_DATA, Res.string.light_name_grey, Res.string.info_grey)
            }
            Block {
                Text(stringResource(Res.string.settings_data), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(Res.string.data_intro), style = MaterialTheme.typography.bodyMedium)
                Text(
                    builtAt?.let { stringResource(Res.string.data_updated, it.substringBefore('T')) }
                        ?: stringResource(Res.string.data_sample),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Sources()
            }
            Block {
                Text(stringResource(Res.string.info_privacy), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(Res.string.info_privacy_text), style = MaterialTheme.typography.bodyMedium)
            }
            Block {
                Text(stringResource(Res.string.info_licences), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(Res.string.info_licences_text), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinkButton(stringResource(Res.string.source_code), REPO_URL)
                    LinkButton("AGPL-3.0", AGPL_URL)
                }
            }
            OutlinedButton(
                onClick = { uriHandler.openUri(ISSUES_URL) },
                shape = CircleShape,
                border = BorderStroke(2.dp, Lime),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(
                    stringResource(Res.string.report_error),
                    color = Lime,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun LegendRow(
    level: LightLevel,
    name: StringResource,
    meaning: StringResource,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LightBadge(level, size = LegendBadge)
        Text(
            stringResource(name) + " · " + stringResource(meaning),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** The data sources and their licences: required attribution. */
@Composable
private fun Sources() {
    val sources =
        listOf(
            Triple("Wikidata", stringResource(Res.string.source_wikidata), "CC0") to WIKIDATA_URL,
            Triple(
                stringResource(Res.string.source_community_name),
                stringResource(Res.string.source_community),
                "CC BY-SA 4.0",
            ) to COMMUNITY_URL,
            Triple(
                "Norges Bank Investment Management",
                stringResource(Res.string.source_nbim),
                stringResource(Res.string.source_nbim_license),
            ) to NBIM_URL,
            Triple("Open Food Facts", stringResource(Res.string.source_off), "ODbL") to OFF_URL,
        )
    Column {
        sources.forEachIndexed { i, (source, url) ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SourceRow(source.first, source.second, source.third, url)
        }
    }
}

@Composable
private fun SourceRow(
    name: String,
    what: String,
    licence: String,
    url: String,
) {
    val uriHandler = LocalUriHandler.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { uriHandler.openUri(url) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            Text(
                "$what · $licence",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(AppIcons.External, contentDescription = null, modifier = Modifier.size(RowIcon))
    }
}
