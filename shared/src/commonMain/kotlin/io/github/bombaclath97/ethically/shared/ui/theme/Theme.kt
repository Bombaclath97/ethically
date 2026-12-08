// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

private val LocalLightColors = staticCompositionLocalOf { AppLights }

/**
 * The app theme: always dark (violet ink and lime, the brand look), Bricolage Grotesque, round shapes, and
 * the traffic-light palette ([AppTheme.lights]).
 */
@Composable
fun EthicAllyTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLightColors provides AppLights) {
        MaterialTheme(
            colorScheme = AppScheme,
            typography = appTypography(),
            shapes = AppShapes,
            content = content,
        )
    }
}

/** What the app theme adds to MaterialTheme. */
object AppTheme {
    /** The traffic-light colors. */
    val lights: LightColors
        @Composable @ReadOnlyComposable
        get() = LocalLightColors.current
}
