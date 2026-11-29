package org.chifinanzi.shared.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.data.SampleVerdicts
import org.chifinanzi.shared.data.VerdictRepository
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.app_name
import org.chifinanzi.shared.resources.check
import org.chifinanzi.shared.resources.not_found
import org.chifinanzi.shared.resources.query_label
import org.chifinanzi.shared.resources.scan
import org.chifinanzi.shared.resources.scan_soon
import org.chifinanzi.shared.resources.tagline
import org.chifinanzi.shared.resources.try_examples
import org.jetbrains.compose.resources.stringResource

/** The whole app: search, then the verdict for the brand found. */
@Composable
fun App(repository: VerdictRepository = SampleVerdicts) {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            var query by rememberSaveable { mutableStateOf("") }
            var shown by rememberSaveable { mutableStateOf<String?>(null) }
            val language = Locale.current.language
            val verdict = shown?.let(repository::find)
            if (verdict != null) {
                VerdictScreen(verdict, language, onBack = { shown = null })
            } else {
                HomeScreen(
                    query = query,
                    onQueryChange = { query = it },
                    onCheck = { shown = it },
                    notFound = shown,
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onCheck: (String) -> Unit,
    notFound: String?,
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
        notFound?.let { Text(stringResource(Res.string.not_found, it), color = MaterialTheme.colorScheme.error) }
        Text(stringResource(Res.string.try_examples), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SampleVerdicts.examples.forEach { example ->
                AssistChip(
                    onClick = {
                        onQueryChange(example)
                        onCheck(example)
                    },
                    label = { Text(example) },
                )
            }
        }
    }
}
