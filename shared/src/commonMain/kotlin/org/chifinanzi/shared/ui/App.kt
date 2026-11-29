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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.chifinanzi.core.products.Barcode
import org.chifinanzi.shared.data.BarcodeLookup
import org.chifinanzi.shared.data.BarcodeResult
import org.chifinanzi.shared.data.EXAMPLES
import org.chifinanzi.shared.data.SampleVerdicts
import org.chifinanzi.shared.data.VerdictRepository
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.app_name
import org.chifinanzi.shared.resources.check
import org.chifinanzi.shared.resources.data_credits
import org.chifinanzi.shared.resources.not_found
import org.chifinanzi.shared.resources.offline
import org.chifinanzi.shared.resources.product_not_found
import org.chifinanzi.shared.resources.query_label
import org.chifinanzi.shared.resources.scan
import org.chifinanzi.shared.resources.scan_soon
import org.chifinanzi.shared.resources.tagline
import org.chifinanzi.shared.resources.try_examples
import org.chifinanzi.shared.resources.unknown_brands
import org.jetbrains.compose.resources.stringResource

/**
 * A full-screen barcode scanner, provided by the platform (camera APIs are not multiplatform):
 * calls onResult with the barcode, or onClose when the user gives up.
 */
typealias BarcodeScanner = @Composable (onResult: (String) -> Unit, onClose: () -> Unit) -> Unit

private sealed interface Lookup {
    data object Idle : Lookup

    data object Searching : Lookup

    data class Found(
        val verdict: BrandVerdict,
    ) : Lookup

    data class NotFound(
        val query: String,
    ) : Lookup

    data class ProductNotFound(
        val barcode: String,
    ) : Lookup

    data object Offline : Lookup

    data class UnknownBrands(
        val product: String,
        val brands: String,
    ) : Lookup
}

/**
 * The whole app: search or scan, then the verdict for the brand found. [loadRepository] opens the data
 * (on Android, the bundled database: see openBundledDatabase); [scanner] is null where scanning is not
 * available yet.
 */
@Composable
fun App(
    loadRepository: suspend () -> VerdictRepository = { SampleVerdicts },
    scanner: BarcodeScanner? = null,
) {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            val repository by produceState<VerdictRepository?>(null) { value = loadRepository() }
            val repo = repository
            if (repo == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                Main(repo, scanner)
            }
        }
    }
}

private suspend fun lookUp(
    query: String,
    repository: VerdictRepository,
    barcodes: BarcodeLookup,
): Lookup {
    if (!Barcode.isValid(query)) return repository.find(query)?.let { Lookup.Found(it) } ?: Lookup.NotFound(query)
    return when (val r = barcodes.lookUp(query)) {
        is BarcodeResult.Found -> Lookup.Found(r.verdict)
        is BarcodeResult.UnknownBrands ->
            Lookup.UnknownBrands(r.product.name ?: query, r.product.brands.joinToString())
        BarcodeResult.ProductNotFound -> Lookup.ProductNotFound(query)
        BarcodeResult.Offline -> Lookup.Offline
    }
}

/** Returns to the search on the system back gesture/button, as the on-screen buttons do. */
@Composable
private fun BackTo(onBack: () -> Unit) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None)) { onBack() }
}

@Composable
private fun Main(
    repository: VerdictRepository,
    scanner: BarcodeScanner?,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    val barcodes = remember(repository) { BarcodeLookup(repository) }
    val language = Locale.current.language
    val lookup by produceState<Lookup>(Lookup.Idle, shown, repository) {
        val q = shown
        value =
            if (q == null) {
                Lookup.Idle
            } else {
                value = Lookup.Searching
                lookUp(q, repository, barcodes)
            }
    }
    val l = lookup
    when {
        scanning && scanner != null -> {
            BackTo { scanning = false }
            scanner(
                { code ->
                    scanning = false
                    query = code
                    shown = code
                },
                { scanning = false },
            )
        }
        l is Lookup.Found -> {
            BackTo { shown = null }
            VerdictScreen(l.verdict, language, onBack = { shown = null })
        }
        else ->
            HomeScreen(
                query = query,
                onQueryChange = { query = it },
                onCheck = { shown = it.trim() },
                onScan = scanner?.let { { scanning = true } },
                lookup = l,
                builtAt = repository.builtAt,
            )
    }
}

@Composable
@Suppress("LongParameterList")
private fun HomeScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onCheck: (String) -> Unit,
    /** Null where scanning is not available. */
    onScan: (() -> Unit)?,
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
            OutlinedButton(onClick = { onScan?.invoke() ?: run { scanInfo = true } }) {
                Text(stringResource(Res.string.scan))
            }
        }
        if (scanInfo) Text(stringResource(Res.string.scan_soon), style = MaterialTheme.typography.bodyMedium)
        LookupMessage(lookup)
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
private fun LookupMessage(lookup: Lookup) {
    val message =
        when (lookup) {
            Lookup.Searching -> return CircularProgressIndicator()
            is Lookup.NotFound -> stringResource(Res.string.not_found, lookup.query)
            is Lookup.ProductNotFound -> stringResource(Res.string.product_not_found, lookup.barcode)
            Lookup.Offline -> stringResource(Res.string.offline)
            is Lookup.UnknownBrands -> stringResource(Res.string.unknown_brands, lookup.product, lookup.brands)
            Lookup.Idle, is Lookup.Found -> return
        }
    Text(message, color = MaterialTheme.colorScheme.error)
}
