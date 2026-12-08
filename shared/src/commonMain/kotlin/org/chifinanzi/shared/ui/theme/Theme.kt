package org.chifinanzi.shared.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

private val LocalLightColors = staticCompositionLocalOf { DayLights }

/**
 * The app theme: its own colors (light and dark, following the system; no dynamic color, so the traffic
 * lights keep their meaning), serif headlines and the traffic-light palette ([AppTheme.lights]).
 */
@Composable
fun ChifinanziTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLightColors provides if (darkTheme) NightLights else DayLights) {
        MaterialTheme(
            colorScheme = if (darkTheme) NightScheme else DayScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/** What the app theme adds to MaterialTheme. */
object AppTheme {
    /** The traffic-light colors of the current theme (light or dark). */
    val lights: LightColors
        @Composable @ReadOnlyComposable
        get() = LocalLightColors.current
}
