package org.chifinanzi.shared.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val OCTAGON_SIDES = 8
private const val GLYPH_INSET = 0.18f
private val DefaultBadge = 32.dp

/** A stop sign: concern. */
private val Octagon: Shape =
    GenericShape { size, _ ->
        val r = minOf(size.width, size.height) / 2
        val step = 2 * PI / OCTAGON_SIDES
        for (i in 0 until OCTAGON_SIDES) {
            val a = step * i + step / 2
            val x = size.width / 2 + r * cos(a).toFloat()
            val y = size.height / 2 + r * sin(a).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

/** A diamond: caution. */
private val Diamond: Shape =
    GenericShape { size, _ ->
        moveTo(size.width / 2, 0f)
        lineTo(size.width, size.height / 2)
        lineTo(size.width / 2, size.height)
        lineTo(0f, size.height / 2)
        close()
    }

private val Squircle = RoundedCornerShape(percent = 30)

/**
 * A traffic-light state: its color, a glyph and a shape, so it reads without color too (colorblind users).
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
        LightLevel.POSITIVE -> AppTheme.lights.green
        LightLevel.NOTHING_FOUND, LightLevel.NO_DATA -> AppTheme.lights.grey
    }

val LightLevel.glyph: ImageVector
    get() =
        when (this) {
            LightLevel.CONCERN, LightLevel.CAUTION -> AppIcons.Alert
            LightLevel.POSITIVE -> AppIcons.Check
            LightLevel.NOTHING_FOUND -> AppIcons.Dash
            LightLevel.NO_DATA -> AppIcons.Unknown
        }

val LightLevel.shape: Shape
    get() =
        when (this) {
            LightLevel.CONCERN -> Octagon
            LightLevel.CAUTION -> Diamond
            LightLevel.POSITIVE, LightLevel.NOTHING_FOUND -> CircleShape
            LightLevel.NO_DATA -> Squircle
        }

/**
 * The badge of a traffic light: shape + glyph + color. Decorative for TalkBack: put the text label next to it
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
        modifier.size(size).background(tone.strong, level.shape),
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
