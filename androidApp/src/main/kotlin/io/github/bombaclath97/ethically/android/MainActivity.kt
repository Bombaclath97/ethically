// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.android

import android.app.LocaleManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.bombaclath97.ethically.shared.data.openBundledDatabase
import io.github.bombaclath97.ethically.shared.profile.ProfileStore
import io.github.bombaclath97.ethically.shared.ui.App
import io.github.bombaclath97.ethically.shared.ui.AppLanguage

/** The Android entry point: all the UI lives in :shared (Compose Multiplatform). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark: light status and navigation bar icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // One store for the activity: it serializes its own writes.
        val profileStore = ProfileStore(filesDir.path)
        setContent {
            App(
                loadRepository = { openBundledDatabase(filesDir.path) },
                scanner = { onResult, onClose -> CameraScanner(onResult, onClose) },
                profileStore = profileStore,
                appLanguage = appLanguage(),
            )
        }
    }

    /**
     * The app's own language (Android 13+, which keeps it per app and recreates the activity on change);
     * before that the app follows the system language.
     */
    private fun appLanguage(): AppLanguage? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val locales = getSystemService(LocaleManager::class.java)
        return object : AppLanguage {
            override val current: String?
                get() =
                    locales.applicationLocales
                        .takeUnless { it.isEmpty }
                        ?.get(0)
                        ?.language

            override fun set(tag: String?) {
                locales.applicationLocales =
                    if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
            }
        }
    }
}
