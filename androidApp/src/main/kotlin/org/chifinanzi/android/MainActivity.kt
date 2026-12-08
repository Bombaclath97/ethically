package org.chifinanzi.android

import android.os.Bundle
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
            )
        }
    }
}
