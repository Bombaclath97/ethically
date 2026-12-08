package org.chifinanzi.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.data.EXAMPLES
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.check
import org.chifinanzi.shared.resources.data_credits
import org.chifinanzi.shared.resources.home_intro
import org.chifinanzi.shared.resources.not_found
import org.chifinanzi.shared.resources.offline
import org.chifinanzi.shared.resources.product_not_found
import org.chifinanzi.shared.resources.query_label
import org.chifinanzi.shared.resources.scan_cta
import org.chifinanzi.shared.resources.scan_cta_sub
import org.chifinanzi.shared.resources.scan_soon
import org.chifinanzi.shared.resources.search_or
import org.chifinanzi.shared.resources.settings
import org.chifinanzi.shared.resources.tagline
import org.chifinanzi.shared.resources.try_examples
import org.chifinanzi.shared.ui.theme.AppIcons
import org.jetbrains.compose.resources.stringResource

private val ScanButtonHeight = 76.dp
private val ScanIcon = 30.dp
private val BigGap = 28.dp
private val Gap = 16.dp
private val SmallGap = 8.dp

@Composable
@Suppress("LongParameterList")
internal fun HomeScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onCheck: (String) -> Unit,
    /** Null where scanning is not available. */
    onScan: (() -> Unit)?,
    onSettings: () -> Unit,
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
    // The credits sit at the bottom of the screen, or after the content when it is taller (large fonts).
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight)) {
            HomeContent(query, onQueryChange, onSettings, onScan, submit, lookup, onCheck)
            Spacer(Modifier.weight(1f))
            Column(Modifier.padding(horizontal = ScreenPadding), verticalArrangement = Arrangement.spacedBy(Gap)) {
                Spacer(Modifier.height(BigGap))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                builtAt?.let {
                    Text(
                        stringResource(Res.string.data_credits, it.substringBefore('T')),
                        Modifier.padding(bottom = Gap),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
@Suppress("LongParameterList", "LongMethod")
private fun HomeContent(
    query: String,
    onQueryChange: (String) -> Unit,
    onSettings: () -> Unit,
    onScan: (() -> Unit)?,
    submit: () -> Unit,
    lookup: Lookup,
    onCheck: (String) -> Unit,
) {
    var scanInfo by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = ScreenPadding, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Wordmark(Modifier.weight(1f))
            IconButton(onClick = onSettings) {
                Icon(AppIcons.Tune, contentDescription = stringResource(Res.string.settings))
            }
        }
        Column(
            Modifier.padding(horizontal = ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Spacer(Modifier.height(SmallGap))
            Text(
                stringResource(Res.string.tagline),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                stringResource(Res.string.home_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(SmallGap))
            ScanButton(onClick = { onScan?.invoke() ?: run { scanInfo = true } })
            if (scanInfo) Text(stringResource(Res.string.scan_soon), style = MaterialTheme.typography.bodyMedium)
            OrDivider()
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text(stringResource(Res.string.query_label)) },
                leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        FilledIconButton(onClick = submit) {
                            Icon(AppIcons.Forward, contentDescription = stringResource(Res.string.check))
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors =
                    OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            LookupMessage(lookup)
            Examples(onPick = {
                onQueryChange(it)
                onCheck(it)
            })
        }
    }
}

/** The primary action: big, full width, impossible to miss. */
@Composable
private fun ScanButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = ScanButtonHeight),
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(),
    ) {
        Icon(AppIcons.Scan, contentDescription = null, modifier = Modifier.size(ScanIcon))
        Column(Modifier.weight(1f).padding(start = Gap)) {
            Text(stringResource(Res.string.scan_cta), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.scan_cta_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = SUBTITLE_ALPHA),
            )
        }
        Icon(AppIcons.Forward, contentDescription = null)
    }
}

private const val SUBTITLE_ALPHA = 0.8f

@Composable
private fun OrDivider() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(Res.string.search_or),
            Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Examples(onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(Res.string.try_examples),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(SmallGap)) {
            EXAMPLES.forEach { example ->
                SuggestionChip(onClick = { onPick(example) }, label = { Text(example) })
            }
        }
    }
}

@Composable
private fun LookupMessage(lookup: Lookup) {
    val message =
        when (lookup) {
            Lookup.Searching ->
                return Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is Lookup.NotFound -> stringResource(Res.string.not_found, lookup.query)
            is Lookup.ProductNotFound -> stringResource(Res.string.product_not_found, lookup.barcode)
            Lookup.Offline -> stringResource(Res.string.offline)
            Lookup.Idle, is Lookup.Found -> return
        }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(message, Modifier.padding(Gap), style = MaterialTheme.typography.bodyMedium)
    }
}
