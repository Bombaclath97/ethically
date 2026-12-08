package org.chifinanzi.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.about_text
import org.chifinanzi.shared.resources.data_intro
import org.chifinanzi.shared.resources.data_sample
import org.chifinanzi.shared.resources.data_updated
import org.chifinanzi.shared.resources.language_button
import org.chifinanzi.shared.resources.language_desc
import org.chifinanzi.shared.resources.settings
import org.chifinanzi.shared.resources.settings_about
import org.chifinanzi.shared.resources.settings_choices
import org.chifinanzi.shared.resources.settings_choices_empty
import org.chifinanzi.shared.resources.settings_data
import org.chifinanzi.shared.resources.settings_language
import org.chifinanzi.shared.resources.source_code
import org.chifinanzi.shared.resources.source_community
import org.chifinanzi.shared.resources.source_community_name
import org.chifinanzi.shared.resources.source_nbim
import org.chifinanzi.shared.resources.source_nbim_license
import org.chifinanzi.shared.resources.source_off
import org.chifinanzi.shared.resources.source_wikidata
import org.chifinanzi.shared.ui.theme.AppIcons
import org.jetbrains.compose.resources.stringResource

/** Where the code lives. Placeholder until the project has its public home. */
const val REPO_URL = "https://github.com/Bombaclath97/chifinanzi"

private const val AGPL_URL = "https://www.gnu.org/licenses/agpl-3.0.html"
private const val WIKIDATA_URL = "https://www.wikidata.org"
private const val NBIM_URL = "https://www.nbim.no/en/responsible-investment/ethical-exclusions/exclusion-of-companies/"
private const val OFF_URL = "https://world.openfoodfacts.org"
private const val COMMUNITY_URL = "$REPO_URL/tree/main/data"

private val Gap = 16.dp
private val SectionGap = 28.dp
private val RowIcon = 18.dp

/**
 * Settings: the user's choices ([profileSection], or a placeholder when null), where the data comes from and
 * under which licences, the language, and what the app is.
 */
@Composable
fun SettingsScreen(
    builtAt: String?,
    profileSection: (@Composable () -> Unit)?,
    openLanguageSettings: (() -> Unit)?,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        BackBar(title = stringResource(Res.string.settings), onBack = onBack)
        Column(
            Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = SectionGap),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Section(stringResource(Res.string.settings_choices)) {
                profileSection?.invoke() ?: Text(
                    stringResource(Res.string.settings_choices_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Section(stringResource(Res.string.settings_data)) {
                Text(stringResource(Res.string.data_intro), style = MaterialTheme.typography.bodyMedium)
                Text(
                    builtAt?.let { stringResource(Res.string.data_updated, it.substringBefore('T')) }
                        ?: stringResource(Res.string.data_sample),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                SourceCard()
            }
            Section(stringResource(Res.string.settings_language)) {
                Text(stringResource(Res.string.language_desc), style = MaterialTheme.typography.bodyMedium)
                openLanguageSettings?.let {
                    OutlinedButton(onClick = it) {
                        Icon(AppIcons.Language, contentDescription = null, modifier = Modifier.size(RowIcon))
                        Text(stringResource(Res.string.language_button), Modifier.padding(start = 8.dp))
                    }
                }
            }
            Section(stringResource(Res.string.settings_about)) {
                Text(stringResource(Res.string.about_text), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinkButton(stringResource(Res.string.source_code), REPO_URL)
                    LinkButton("AGPL-3.0", AGPL_URL)
                }
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.padding(top = Gap), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Kicker(title)
        content()
    }
}

/** The data sources and their licences: required attribution. */
@Composable
private fun SourceCard() {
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
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            sources.forEachIndexed { i, (source, url) ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SourceRow(source.first, source.second, source.third, url)
            }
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
            .padding(horizontal = Gap, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            Text(what, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Text(
                    licence,
                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Icon(AppIcons.External, contentDescription = null, modifier = Modifier.size(RowIcon))
    }
}
