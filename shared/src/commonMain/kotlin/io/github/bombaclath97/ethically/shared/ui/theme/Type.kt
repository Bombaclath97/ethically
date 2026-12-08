// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.bricolage_bold
import io.github.bombaclath97.ethically.shared.resources.bricolage_extrabold
import io.github.bombaclath97.ethically.shared.resources.bricolage_regular
import io.github.bombaclath97.ethically.shared.resources.bricolage_semibold
import org.jetbrains.compose.resources.Font

/**
 * Bricolage Grotesque (SIL OFL 1.1, bundled: composeResources/font), static instances cut from the variable
 * font: text weights at a small optical size, ExtraBold at a display one.
 */
@Composable
internal fun bricolage(): FontFamily =
    FontFamily(
        Font(Res.font.bricolage_regular, FontWeight.Normal),
        Font(Res.font.bricolage_semibold, FontWeight.SemiBold),
        Font(Res.font.bricolage_bold, FontWeight.Bold),
        Font(Res.font.bricolage_extrabold, FontWeight.ExtraBold),
    )

private val Tight = (-0.02).em
private val Tighter = (-0.03).em
private val Caps = 0.1.em

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    line: Int,
    tracking: TextUnit = TextUnit.Unspecified,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking,
)

@Composable
@Suppress("MagicNumber")
internal fun appTypography(): Typography {
    val f = bricolage()
    return Typography(
        displayLarge = style(f, FontWeight.ExtraBold, 60, 62, Tighter),
        displayMedium = style(f, FontWeight.ExtraBold, 40, 42, Tighter),
        displaySmall = style(f, FontWeight.ExtraBold, 30, 34, Tight),
        headlineLarge = style(f, FontWeight.ExtraBold, 28, 32, Tight),
        headlineMedium = style(f, FontWeight.ExtraBold, 26, 30, Tight),
        headlineSmall = style(f, FontWeight.ExtraBold, 22, 26, Tight),
        titleLarge = style(f, FontWeight.ExtraBold, 19, 24),
        titleMedium = style(f, FontWeight.Bold, 16, 21),
        titleSmall = style(f, FontWeight.Bold, 14, 19),
        bodyLarge = style(f, FontWeight.SemiBold, 18, 24),
        bodyMedium = style(f, FontWeight.Normal, 15, 21),
        bodySmall = style(f, FontWeight.Normal, 13, 18),
        labelLarge = style(f, FontWeight.Bold, 15, 20),
        // Section kickers ("CHI C'È DIETRO"): upper case, widely tracked.
        labelMedium = style(f, FontWeight.ExtraBold, 12, 16, Caps),
        labelSmall = style(f, FontWeight.SemiBold, 12, 16),
    )
}
