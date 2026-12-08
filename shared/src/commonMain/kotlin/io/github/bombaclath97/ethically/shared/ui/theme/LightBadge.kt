// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val GLYPH_INSET = 0.2f
private val DefaultBadge = 32.dp

/**
 * A traffic-light state: its color and a glyph, so it reads without color too (colorblind users).
 * Always shown with its text label next to it.
 */
enum class LightLevel {
    /** Red: concern found. */
    CONCERN,

    /** Amber: something to weigh (e.g. for an overall light). */
    CAUTION,

    /** Green: positive. */
    POSITIVE,

    /** Grey: sources looked at, nothing found. */
    NOTHING_FOUND,

    /** Grey: nothing to look at. */
    NO_DATA,
}

/** The color of a [LightLevel] in the current theme. */
@Composable
fun LightLevel.tone(): LightTone =
    when (this) {
        LightLevel.CONCERN -> AppTheme.lights.red
        LightLevel.CAUTION -> AppTheme.lights.amber
        // "Looked, found nothing" reads as fine: green, like a positive result.
        LightLevel.POSITIVE, LightLevel.NOTHING_FOUND -> AppTheme.lights.green
        LightLevel.NO_DATA -> AppTheme.lights.grey
    }

val LightLevel.glyph: ImageVector
    get() =
        when (this) {
            LightLevel.CONCERN -> AppIcons.Close
            LightLevel.CAUTION -> AppIcons.Alert
            LightLevel.POSITIVE, LightLevel.NOTHING_FOUND -> AppIcons.Check
            LightLevel.NO_DATA -> AppIcons.Unknown
        }

/**
 * The badge of a traffic light: round, with a glyph and a color. Decorative for TalkBack: put the text label next to it
 * (it is what gets read).
 */
@Composable
fun LightBadge(
    level: LightLevel,
    modifier: Modifier = Modifier,
    size: Dp = DefaultBadge,
) {
    val tone = level.tone()
    Box(
        modifier.size(size).background(tone.strong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            level.glyph,
            contentDescription = null,
            tint = tone.onStrong,
            modifier = Modifier.size(size).padding(size * GLYPH_INSET),
        )
    }
}
