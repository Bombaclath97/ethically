// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.bombaclath97.ethically.core.products.Barcode
import io.github.bombaclath97.ethically.shared.data.BarcodeLookup
import io.github.bombaclath97.ethically.shared.data.BarcodeResult
import io.github.bombaclath97.ethically.shared.data.SampleVerdicts
import io.github.bombaclath97.ethically.shared.data.VerdictRepository
import io.github.bombaclath97.ethically.shared.model.BrandVerdict
import io.github.bombaclath97.ethically.shared.model.CriterionInfo
import io.github.bombaclath97.ethically.shared.profile.ProfileStore
import io.github.bombaclath97.ethically.shared.profile.UserProfile
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.loading
import io.github.bombaclath97.ethically.shared.ui.theme.EthicAllyTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What the app needs before showing anything: the data, the user's choices, and whether it is the first launch. */
private class Loaded(
    val repository: VerdictRepository,
    val profile: UserProfile,
    val firstRun: Boolean,
)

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
 * - [profileStore] keeps the user's choices of criteria on the device; null keeps them until the app is closed.
 * - [appLanguage] lets the user pick the app's language, where the platform allows it.
 */
@Composable
fun App(
    loadRepository: suspend () -> VerdictRepository = { SampleVerdicts },
    scanner: BarcodeScanner? = null,
    profileStore: ProfileStore? = null,
    appLanguage: AppLanguage? = null,
) {
    EthicAllyTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val loaded by produceState<Loaded?>(null) {
                value =
                    Loaded(
                        loadRepository(),
                        profileStore?.load() ?: UserProfile(),
                        firstRun = profileStore?.exists() == false,
                    )
            }
            val repo = loaded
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
                Main(repo.repository, scanner, repo.profile, repo.firstRun, profileStore, appLanguage)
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

/** The user's choices among all the [criteria] of the data. */
@Composable
private fun ChoicesScreen(
    criteria: List<CriterionInfo>,
    profile: UserProfile,
    language: String,
    onBack: () -> Unit,
    onChange: (UserProfile) -> Unit,
) {
    ProfileSettings(criteria, profile, language, onChange, onBack, Modifier.safeDrawingPadding())
}

@Composable
@Suppress("LongParameterList", "LongMethod")
private fun Main(
    repository: VerdictRepository,
    scanner: BarcodeScanner?,
    savedProfile: UserProfile,
    firstRun: Boolean,
    profileStore: ProfileStore?,
    appLanguage: AppLanguage?,
) {
    var welcome by rememberSaveable { mutableStateOf(firstRun) }
    var query by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var info by rememberSaveable { mutableStateOf(false) }
    val criteria by produceState(emptyList(), repository) { value = repository.criteria() }
    var profile by remember { mutableStateOf(savedProfile) }
    val scope = rememberCoroutineScope()
    val language = Locale.current.language
    val l = rememberLookup(shown, repository)
    val save: (UserProfile) -> Unit = { changed ->
        profile = changed
        profileStore?.let { store -> scope.launch { store.save(changed) } }
    }
    when {
        // Saving at the end marks the welcome as seen, even when no choice was changed.
        welcome ->
            WelcomeScreen(criteria, profile, language, onChange = save) {
                welcome = false
                save(profile)
            }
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
        choosing -> {
            BackTo { choosing = false }
            ChoicesScreen(criteria, profile, language, onBack = { choosing = false }, onChange = save)
        }
        settings -> {
            BackTo { settings = false }
            SettingsScreen(
                enabledChoices = criteria.count { profile.isEnabled(it.id, it.optIn) },
                totalChoices = criteria.size,
                appLanguage = appLanguage,
                onChoices = { choosing = true },
                onBack = { settings = false },
            )
        }
        info -> {
            BackTo { info = false }
            InfoScreen(builtAt = repository.builtAt, onBack = { info = false })
        }
        l is Lookup.Found -> {
            BackTo { shown = null }
            VerdictScreen(l.verdict, language, onBack = { shown = null }, profile = profile)
        }
        else ->
            HomeScreen(
                query = query,
                onQueryChange = { query = it },
                onCheck = { shown = it.trim() },
                onScan = scanner?.let { { scanning = true } },
                onSettings = { settings = true },
                onInfo = { info = true },
                lookup = l,
                builtAt = repository.builtAt,
            )
    }
}
