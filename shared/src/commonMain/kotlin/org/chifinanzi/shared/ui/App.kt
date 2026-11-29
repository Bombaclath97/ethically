package org.chifinanzi.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.data.EXAMPLES
import org.chifinanzi.shared.data.SampleVerdicts
import org.chifinanzi.shared.data.VerdictRepository
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.app_name
import org.chifinanzi.shared.resources.barcode_soon
import org.chifinanzi.shared.resources.check
import org.chifinanzi.shared.resources.data_credits
import org.chifinanzi.shared.resources.not_found
import org.chifinanzi.shared.resources.query_label
import org.chifinanzi.shared.resources.scan
import org.chifinanzi.shared.resources.scan_soon
import org.chifinanzi.shared.resources.tagline
import org.chifinanzi.shared.resources.try_examples
import org.jetbrains.compose.resources.stringResource

private sealed interface Lookup {
    data object Idle : Lookup

    data object Searching : Lookup

    data class Found(
        val verdict: BrandVerdict,
    ) : Lookup

    data class NotFound(
        val query: String,
    ) : Lookup
}

/**
 * The whole app: search, then the verdict for the brand found. [loadRepository] opens the data
 * (on Android, the bundled database: see openBundledDatabase).
 */
@Composable
fun App(loadRepository: suspend () -> VerdictRepository = { SampleVerdicts }) {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            val repository by produceState<VerdictRepository?>(null) { value = loadRepository() }
            val repo = repository
            if (repo == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                Main(repo)
            }
        }
    }
}

@Composable
private fun Main(repository: VerdictRepository) {
    var query by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    val language = Locale.current.language
    val lookup by produceState<Lookup>(Lookup.Idle, shown, repository) {
        val q = shown
        value =
            if (q == null) {
                Lookup.Idle
            } else {
                value = Lookup.Searching
                repository.find(q)?.let { Lookup.Found(it) } ?: Lookup.NotFound(q)
            }
    }
    when (val l = lookup) {
        is Lookup.Found -> VerdictScreen(l.verdict, language, onBack = { shown = null })
        else ->
            HomeScreen(
                query = query,
                onQueryChange = { query = it },
                onCheck = { shown = it.trim() },
                lookup = l,
                builtAt = repository.builtAt,
            )
    }
}

@Composable
private fun HomeScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onCheck: (String) -> Unit,
    lookup: Lookup,
    builtAt: String?,
) {
    var scanInfo by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.displaySmall)
        Text(stringResource(Res.string.tagline), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(stringResource(Res.string.query_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onCheck(query) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { onCheck(query) },
                enabled = query.isNotBlank(),
            ) { Text(stringResource(Res.string.check)) }
            OutlinedButton(onClick = { scanInfo = true }) { Text(stringResource(Res.string.scan)) }
        }
        if (scanInfo) Text(stringResource(Res.string.scan_soon), style = MaterialTheme.typography.bodyMedium)
        when (lookup) {
            Lookup.Searching -> CircularProgressIndicator()
            is Lookup.NotFound -> NotFoundMessage(lookup.query)
            else -> Unit
        }
        Text(stringResource(Res.string.try_examples), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EXAMPLES.forEach { example ->
                AssistChip(
                    onClick = {
                        onQueryChange(example)
                        onCheck(example)
                    },
                    label = { Text(example) },
                )
            }
        }
        builtAt?.let {
            Text(
                stringResource(Res.string.data_credits, it.substringBefore('T')),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NotFoundMessage(query: String) {
    // Barcodes need a product database (Open Food Facts...): they come with the scanner.
    val message =
        if (query.isNotEmpty() && query.all { it.isDigit() }) {
            stringResource(Res.string.barcode_soon)
        } else {
            stringResource(Res.string.not_found, query)
        }
    Text(message, color = MaterialTheme.colorScheme.error)
}
