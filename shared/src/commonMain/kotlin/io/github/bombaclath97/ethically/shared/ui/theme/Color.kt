// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Direction "C": deep violet ink, a lime accent, full traffic-light colors. Always dark (the brand look):
// dynamic color is off so the lights always mean the same thing.

/** The darkest ink: text on lime and on the lights, the scanner's background. */
val Ink = Color(0xFF0B0818)

/** The screens' background. */
val Violet = Color(0xFF1D1638)

/** Cards and buttons on the background. */
val VioletRaised = Color(0xFF2C2452)

/** Dividers inside cards. */
val VioletLine = Color(0xFF3A3166)

/** The rail of the control chain, grey lights. */
val VioletMuted = Color(0xFF6C5FA8)

/** The accent: the scan button, the ultimate owner, "Ethic" in the wordmark. */
val Lime = Color(0xFFC6F432)

/** The second green of the wordmark ("Ally"). */
val LeafGreen = Color(0xFF63B32E)

/** Secondary text on the background (≥ 7:1 on [Violet]). */
val MutedText = Color(0xFFCFC8EA)

private val White = Color(0xFFFFFFFF)
private val ErrorRed = Color(0xFFFF5A4E)

internal val AppScheme =
    darkColorScheme(
        primary = Lime,
        onPrimary = Ink,
        primaryContainer = Lime,
        onPrimaryContainer = Ink,
        inversePrimary = LeafGreen,
        secondary = MutedText,
        onSecondary = Ink,
        secondaryContainer = VioletRaised,
        onSecondaryContainer = White,
        tertiary = LeafGreen,
        onTertiary = Ink,
        tertiaryContainer = VioletRaised,
        onTertiaryContainer = White,
        error = ErrorRed,
        onError = Ink,
        errorContainer = VioletRaised,
        onErrorContainer = White,
        background = Violet,
        onBackground = White,
        surface = Violet,
        onSurface = White,
        surfaceVariant = VioletRaised,
        onSurfaceVariant = MutedText,
        surfaceTint = Lime,
        surfaceBright = VioletRaised,
        surfaceDim = Ink,
        surfaceContainerLowest = Ink,
        surfaceContainerLow = VioletRaised,
        surfaceContainer = VioletRaised,
        surfaceContainerHigh = VioletRaised,
        surfaceContainerHighest = VioletLine,
        outline = VioletMuted,
        outlineVariant = VioletLine,
        inverseSurface = White,
        inverseOnSurface = Ink,
        scrim = Ink,
    )

/**
 * One traffic-light color: [strong] for the badge fill (with [onStrong] on it), [container] for a card
 * about that light, [tint] laid over the whole result screen (barely there).
 */
@Immutable
data class LightTone(
    val strong: Color,
    val onStrong: Color,
    val container: Color,
    val tint: Color,
)

/**
 * The traffic-light colors. Never use them alone: always with a shape/icon and a text label
 * (see LightBadge), for colorblind users and for TalkBack.
 */
@Immutable
data class LightColors(
    val red: LightTone,
    val amber: LightTone,
    val green: LightTone,
    val grey: LightTone,
)

private const val CONTAINER_ALPHA = 0.16f
private const val RED_TINT = 0.10f
private const val AMBER_TINT = 0.08f
private const val GREEN_TINT = 0.07f

private fun tone(
    strong: Color,
    tintAlpha: Float,
) = LightTone(strong, Ink, strong.copy(alpha = CONTAINER_ALPHA), strong.copy(alpha = tintAlpha))

internal val AppLights =
    LightColors(
        red = tone(ErrorRed, RED_TINT),
        amber = tone(Color(0xFFFFC93C), AMBER_TINT),
        green = tone(Color(0xFF5BE49B), GREEN_TINT),
        grey = LightTone(VioletMuted, White, VioletRaised, Color.Transparent),
    )
