package org.chifinanzi.android

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.chifinanzi.shared.data.openBundledDatabase
import org.chifinanzi.shared.profile.ProfileStore
import org.chifinanzi.shared.ui.App

/** The Android entry point: all the UI lives in :shared (Compose Multiplatform). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // One store for the activity: it serializes its own writes.
        val profileStore = ProfileStore(filesDir.path)
        setContent {
            App(
                loadRepository = { openBundledDatabase(filesDir.path) },
                scanner = { onResult, onClose -> CameraScanner(onResult, onClose) },
                profileStore = profileStore,
                openLanguageSettings = languageSettings(),
            )
        }
    }

    /** The system's per-app language setting (Android 13+); before that the app follows the system language. */
    private fun languageSettings(): (() -> Unit)? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            {
                startActivity(
                    Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", packageName, null)),
                )
            }
        } else {
            null
        }
}
