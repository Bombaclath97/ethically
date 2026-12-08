// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private const val GRID = 24f
private const val STROKE = 2f
private const val BOLD_STROKE = 2.6f

/** Builds a 24×24 line icon (tinted by Icon like any other) from stroked paths. */
private fun lineIcon(
    name: String,
    autoMirror: Boolean = false,
    stroke: Float = STROKE,
    paths: List<PathBuilder.() -> Any>,
    filled: List<PathBuilder.() -> Any> = emptyList(),
): ImageVector =
    ImageVector
        .Builder(name, GRID.dp, GRID.dp, GRID, GRID, autoMirror = autoMirror)
        .apply {
            paths.forEach {
                path(
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = stroke,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathBuilder = { it() },
                )
            }
            filled.forEach { p -> path(fill = SolidColor(Color.Black)) { p() } }
        }.build()

/** An open polyline through the points (x0, y0, x1, y1, ...). */
private fun poly(vararg xy: Float): PathBuilder.() -> Unit =
    {
        moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
    }

/** A circle as two arcs. */
private fun PathBuilder.circle(
    cx: Float,
    cy: Float,
    r: Float,
) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx + r, y1 = cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx - r, y1 = cy)
    close()
}

/** The app's icons: simple original line drawings, so no icon library is needed. */
@Suppress("MagicNumber")
object AppIcons {
    val Back: ImageVector by lazy {
        lineIcon(
            "Back",
            autoMirror = true,
            paths =
                listOf(poly(19f, 12f, 5f, 12f), {
                    moveTo(11f, 6f)
                    lineTo(5f, 12f)
                    lineTo(11f, 18f)
                }),
        )
    }

    val Forward: ImageVector by lazy {
        lineIcon(
            "Forward",
            autoMirror = true,
            paths =
                listOf(poly(5f, 12f, 19f, 12f), {
                    moveTo(13f, 6f)
                    lineTo(19f, 12f)
                    lineTo(13f, 18f)
                }),
        )
    }

    val Close: ImageVector by lazy {
        lineIcon("Close", paths = listOf(poly(6f, 6f, 18f, 18f), poly(18f, 6f, 6f, 18f)))
    }

    val Search: ImageVector by lazy {
        lineIcon("Search", paths = listOf({ circle(10.5f, 10.5f, 6f) }, poly(15f, 15f, 20f, 20f)))
    }

    /** Sliders: the settings. */
    val Tune: ImageVector by lazy {
        lineIcon(
            "Tune",
            paths =
                listOf(
                    poly(4f, 6f, 20f, 6f),
                    poly(4f, 12f, 20f, 12f),
                    poly(4f, 18f, 20f, 18f),
                ),
            filled = listOf({ circle(9f, 6f, 2.6f) }, { circle(16f, 12f, 2.6f) }, { circle(7f, 18f, 2.6f) }),
        )
    }

    /** A viewfinder with barcode bars. */
    val Scan: ImageVector by lazy {
        lineIcon(
            "Scan",
            paths =
                listOf(
                    poly(3f, 8f, 3f, 3f, 8f, 3f),
                    poly(16f, 3f, 21f, 3f, 21f, 8f),
                    poly(21f, 16f, 21f, 21f, 16f, 21f),
                    poly(8f, 21f, 3f, 21f, 3f, 16f),
                    poly(7.5f, 8f, 7.5f, 16f),
                    poly(10.5f, 8f, 10.5f, 16f),
                    poly(13.5f, 8f, 13.5f, 16f),
                    poly(16.5f, 8f, 16.5f, 16f),
                ),
        )
    }

    val FlashOn: ImageVector by lazy {
        lineIcon("FlashOn", paths = listOf(::bolt))
    }

    val FlashOff: ImageVector by lazy {
        lineIcon("FlashOff", paths = listOf(::bolt, poly(4f, 4f, 20f, 20f)))
    }

    /** An arrow out of a box: opens a web page. */
    val External: ImageVector by lazy {
        lineIcon(
            "External",
            autoMirror = true,
            paths =
                listOf(
                    poly(14f, 4f, 20f, 4f, 20f, 10f),
                    poly(20f, 4f, 11f, 13f),
                    {
                        moveTo(18f, 14f)
                        lineTo(18f, 20f)
                        lineTo(4f, 20f)
                        lineTo(4f, 6f)
                        lineTo(10f, 6f)
                    },
                ),
        )
    }

    val Language: ImageVector by lazy {
        lineIcon(
            "Language",
            paths =
                listOf(
                    { circle(12f, 12f, 9f) },
                    poly(3f, 12f, 21f, 12f),
                    {
                        moveTo(12f, 3f)
                        curveTo(8.5f, 7f, 8.5f, 17f, 12f, 21f)
                        curveTo(15.5f, 17f, 15.5f, 7f, 12f, 3f)
                    },
                ),
        )
    }

    val CameraOff: ImageVector by lazy {
        lineIcon(
            "CameraOff",
            paths =
                listOf(
                    {
                        moveTo(3f, 8f)
                        lineTo(3f, 19f)
                        lineTo(21f, 19f)
                        lineTo(21f, 8f)
                        lineTo(16.5f, 8f)
                        lineTo(15f, 5f)
                        lineTo(9f, 5f)
                        lineTo(7.5f, 8f)
                        close()
                    },
                    { circle(12f, 13f, 3.5f) },
                    poly(3f, 3f, 21f, 21f),
                ),
        )
    }

    // Traffic-light glyphs, drawn inside the badge: the state is never told by color alone.

    /** Concern found. */
    val Alert: ImageVector by lazy {
        lineIcon(
            "Alert",
            stroke = BOLD_STROKE,
            paths = listOf(poly(12f, 6f, 12f, 13.5f)),
            filled = listOf({ circle(12f, 18f, 1.6f) }),
        )
    }

    /** Positive. */
    val Check: ImageVector by lazy {
        lineIcon("Check", stroke = BOLD_STROKE, paths = listOf(poly(5.5f, 12.5f, 10f, 17f, 18.5f, 7.5f)))
    }

    /** Nothing found: looked, and nothing there. */
    val Dash: ImageVector by lazy {
        lineIcon("Dash", stroke = BOLD_STROKE, paths = listOf(poly(6.5f, 12f, 17.5f, 12f)))
    }

    /** No data. */
    val Unknown: ImageVector by lazy {
        lineIcon(
            "Unknown",
            stroke = BOLD_STROKE,
            paths =
                listOf({
                    moveTo(8.5f, 9f)
                    curveTo(8.5f, 6.8f, 10f, 5.5f, 12f, 5.5f)
                    curveTo(14f, 5.5f, 15.5f, 6.8f, 15.5f, 8.8f)
                    curveTo(15.5f, 11.5f, 12f, 11.8f, 12f, 14.2f)
                }),
            filled = listOf({ circle(12f, 18.4f, 1.6f) }),
        )
    }

    private fun bolt(builder: PathBuilder) =
        with(builder) {
            moveTo(13f, 2.5f)
            lineTo(5.5f, 13.5f)
            lineTo(11.5f, 13.5f)
            lineTo(10.5f, 21.5f)
            lineTo(18.5f, 10.5f)
            lineTo(12.5f, 10.5f)
            close()
        }
}
