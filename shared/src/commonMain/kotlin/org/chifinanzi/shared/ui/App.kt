package org.chifinanzi.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.chifinanzi.core.products.Barcode
import org.chifinanzi.shared.data.BarcodeLookup
import org.chifinanzi.shared.data.BarcodeResult
import org.chifinanzi.shared.data.SampleVerdicts
import org.chifinanzi.shared.data.VerdictRepository
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.loading
import org.chifinanzi.shared.ui.theme.ChifinanziTheme
import org.jetbrains.compose.resources.stringResource

/**
 * A full-screen barcode scanner, provided by the platform (camera APIs are not multiplatform):
 * calls onResult with the barcode, or onClose when the user gives up.
 */
typealias BarcodeScanner = @Composable (onResult: (String) -> Unit, onClose: () -> Unit) -> Unit

internal sealed interface Lookup {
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
}

/**
 * The whole app: search or scan, then the verdict for the brand found; settings from the home screen.
 *
 * - [loadRepository] opens the data (on Android, the bundled database: see openBundledDatabase).
 * - [scanner] is null where scanning is not available yet.
 * - [verdictSummary] is drawn at the top of every verdict, above the details (e.g. one overall light).
 * - [profileSection] fills "Your choices" in the settings; null shows a placeholder.
 * - [openLanguageSettings] opens the system's per-app language setting, where there is one.
 */
@Composable
@Suppress("LongParameterList")
fun App(
    loadRepository: suspend () -> VerdictRepository = { SampleVerdicts },
    scanner: BarcodeScanner? = null,
    verdictSummary: @Composable (BrandVerdict) -> Unit = {},
    profileSection: (@Composable () -> Unit)? = null,
    openLanguageSettings: (() -> Unit)? = null,
) {
    ChifinanziTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val repository by produceState<VerdictRepository?>(null) { value = loadRepository() }
            val repo = repository
            if (repo == null) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Wordmark()
                    CircularProgressIndicator()
                    Text(stringResource(Res.string.loading), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Main(repo, scanner, verdictSummary, profileSection, openLanguageSettings)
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
        BarcodeResult.ProductNotFound -> Lookup.ProductNotFound(query)
        BarcodeResult.Offline -> Lookup.Offline
    }
}

/** The result of looking [query] up: idle without one, searching, then what was found. */
@Composable
private fun rememberLookup(
    query: String?,
    repository: VerdictRepository,
): Lookup {
    val barcodes = remember(repository) { BarcodeLookup(repository) }
    val lookup by produceState<Lookup>(Lookup.Idle, query, repository) {
        value =
            if (query == null) {
                Lookup.Idle
            } else {
                value = Lookup.Searching
                lookUp(query, repository, barcodes)
            }
    }
    return lookup
}

/** Returns to the previous screen on the system back gesture/button, as the on-screen buttons do. */
@Composable
private fun BackTo(onBack: () -> Unit) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None)) { onBack() }
}

@Composable
@Suppress("LongParameterList")
private fun Main(
    repository: VerdictRepository,
    scanner: BarcodeScanner?,
    verdictSummary: @Composable (BrandVerdict) -> Unit,
    profileSection: (@Composable () -> Unit)?,
    openLanguageSettings: (() -> Unit)?,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val language = Locale.current.language
    val l = rememberLookup(shown, repository)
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
        settings -> {
            BackTo { settings = false }
            SettingsScreen(
                builtAt = repository.builtAt,
                profileSection = profileSection,
                openLanguageSettings = openLanguageSettings,
                onBack = { settings = false },
            )
        }
        l is Lookup.Found -> {
            BackTo { shown = null }
            VerdictScreen(
                l.verdict,
                language,
                onBack = { shown = null },
                summary = { verdictSummary(l.verdict) },
            )
        }
        else ->
            HomeScreen(
                query = query,
                onQueryChange = { query = it },
                onCheck = { shown = it.trim() },
                onScan = scanner?.let { { scanning = true } },
                onSettings = { settings = true },
                lookup = l,
                builtAt = repository.builtAt,
            )
    }
}
