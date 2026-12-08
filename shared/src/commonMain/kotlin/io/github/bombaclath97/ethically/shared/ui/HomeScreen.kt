// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.data.EXAMPLES
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.add_to_off
import io.github.bombaclath97.ethically.shared.resources.check
import io.github.bombaclath97.ethically.shared.resources.home_sources
import io.github.bombaclath97.ethically.shared.resources.home_tagline
import io.github.bombaclath97.ethically.shared.resources.info
import io.github.bombaclath97.ethically.shared.resources.not_found
import io.github.bombaclath97.ethically.shared.resources.offline
import io.github.bombaclath97.ethically.shared.resources.product_not_found
import io.github.bombaclath97.ethically.shared.resources.scan_short
import io.github.bombaclath97.ethically.shared.resources.scan_soon
import io.github.bombaclath97.ethically.shared.resources.search_by_brand
import io.github.bombaclath97.ethically.shared.resources.search_placeholder
import io.github.bombaclath97.ethically.shared.resources.settings
import io.github.bombaclath97.ethically.shared.resources.try_examples
import io.github.bombaclath97.ethically.shared.ui.theme.AppIcons
import io.github.bombaclath97.ethically.shared.ui.theme.Ink
import io.github.bombaclath97.ethically.shared.ui.theme.Lime
import io.github.bombaclath97.ethically.shared.ui.theme.VioletRaised
import org.jetbrains.compose.resources.stringResource

/** Where to get the Open Food Facts app, which adds a product with photos in a minute. */
private const val OFF_APP_URL = "https://world.openfoodfacts.org/open-food-facts-mobile-app"

private val ScanDisc = 200.dp
private val ScanHalo = 10.dp
private val ScanIcon = 44.dp
private val SearchHeight = 56.dp
private val Gap = 16.dp
private val SmallGap = 8.dp

/**
 * Home: the name, one sentence, a big round scan button, and a search field. Settings and the "?" (info,
 * sources, licences) sit in the top corner.
 */
@Composable
@Suppress("LongParameterList")
internal fun HomeScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onCheck: (String) -> Unit,
    /** Null where scanning is not available. */
    onScan: (() -> Unit)?,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
    lookup: Lookup,
    builtAt: String?,
) {
    val focus = LocalFocusManager.current
    val submit = {
        if (query.isNotBlank()) {
            focus.clearFocus()
            onCheck(query)
        }
    }
    var scanInfo by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    // The scan button sits in the free space; with large fonts the page scrolls instead.
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = ScreenPadding, vertical = SmallGap),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                RoundIconButton(AppIcons.Unknown, stringResource(Res.string.info), onInfo)
                RoundIconButton(AppIcons.Tune, stringResource(Res.string.settings), onSettings)
            }
            Wordmark(Modifier.padding(top = Gap))
            Text(stringResource(Res.string.home_tagline), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            ScanButton(onClick = { onScan?.invoke() ?: run { scanInfo = true } })
            if (scanInfo) {
                Text(
                    stringResource(Res.string.scan_soon),
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.weight(1f))
            SearchField(query, onQueryChange, submit, Modifier.focusRequester(searchFocus))
            LookupMessage(lookup) {
                onQueryChange("")
                searchFocus.requestFocus()
            }
            // Only a build without the database shows (fictional) examples: no real brand is suggested.
            if (builtAt == null) {
                Examples(onPick = {
                    onQueryChange(it)
                    onCheck(it)
                })
            }
            Text(
                stringResource(Res.string.home_sources, builtAt?.substringBefore('T').orEmpty()),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The primary action: a big lime disc, impossible to miss. */
@Composable
private fun ScanButton(onClick: () -> Unit) {
    // A halo ring around the disc, like a sticker.
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(ScanDisc + ScanHalo * 2).background(VioletRaised, CircleShape))
        Button(
            onClick = onClick,
            shape = CircleShape,
            modifier = Modifier.size(ScanDisc),
            colors = ButtonDefaults.buttonColors(),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(AppIcons.Scan, contentDescription = null, modifier = Modifier.size(ScanIcon))
                Spacer(Modifier.height(SmallGap))
                Text(stringResource(Res.string.scan_short), style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    submit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(Res.string.search_placeholder)) },
        leadingIcon = { Icon(AppIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
            if (query.isNotBlank()) {
                FilledIconButton(onClick = submit) {
                    Icon(AppIcons.Forward, contentDescription = stringResource(Res.string.check))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        textStyle = MaterialTheme.typography.titleMedium,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = VioletRaised,
                unfocusedContainerColor = VioletRaised,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
        modifier = modifier.fillMaxWidth().heightIn(min = SearchHeight),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Examples(onPick: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SmallGap),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.try_examples),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EXAMPLES.forEach { example ->
            SuggestionChip(
                onClick = { onPick(example) },
                label = { Text(example) },
                shape = CircleShape,
                border = null,
                colors = SuggestionChipDefaults.suggestionChipColors(containerColor = VioletRaised),
            )
        }
    }
}

/**
 * What the last search led to, when it is not a result. For a barcode no database knows: search the brand on
 * the package instead, or add the product to Open Food Facts (which helps everyone).
 */
@Composable
private fun LookupMessage(
    lookup: Lookup,
    onSearchBrand: () -> Unit,
) {
    val message =
        when (lookup) {
            Lookup.Searching ->
                return Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is Lookup.NotFound -> stringResource(Res.string.not_found, lookup.query)
            is Lookup.ProductNotFound -> stringResource(Res.string.product_not_found, lookup.barcode)
            Lookup.Offline -> stringResource(Res.string.offline)
            Lookup.Idle, is Lookup.Found -> return
        }
    val uriHandler = LocalUriHandler.current
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = Ink,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(Gap), verticalArrangement = Arrangement.spacedBy(SmallGap)) {
            Text(message, style = MaterialTheme.typography.bodyMedium)
            if (lookup is Lookup.ProductNotFound) {
                Button(
                    onClick = onSearchBrand,
                    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Lime),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(Res.string.search_by_brand)) }
                OutlinedButton(
                    onClick = { uriHandler.openUri(OFF_APP_URL) },
                    border = BorderStroke(2.dp, Ink),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(Res.string.add_to_off), textAlign = TextAlign.Center) }
            }
        }
    }
}
