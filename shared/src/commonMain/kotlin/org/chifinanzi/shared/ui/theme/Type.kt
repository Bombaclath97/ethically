package org.chifinanzi.shared.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// No bundled fonts (APK size): the platform's serif for headlines (a newspaper/leaflet voice), its sans for the
// rest. Both are free fonts on Android (Noto Serif, Roboto) and iOS ships its own.
private val Headline = FontFamily.Serif
private val Body = FontFamily.Default

private val DisplaySize = 40.sp
private val DisplayLine = 46.sp
private val DisplayMediumSize = 34.sp
private val DisplayMediumLine = 40.sp
private val HeadlineLargeSize = 30.sp
private val HeadlineLargeLine = 36.sp
private val HeadlineSize = 26.sp
private val HeadlineLine = 32.sp
private val HeadlineSmallSize = 22.sp
private val HeadlineSmallLine = 28.sp
private val TitleLargeSize = 20.sp
private val TitleLargeLine = 26.sp
private val TitleSize = 17.sp
private val TitleLine = 23.sp
private val TitleSmallSize = 14.sp
private val TitleSmallLine = 20.sp
private val BodyLargeSize = 16.sp
private val BodyLargeLine = 24.sp
private val BodySize = 15.sp
private val BodyLine = 22.sp
private val BodySmallSize = 13.sp
private val BodySmallLine = 19.sp
private val LabelLargeSize = 14.sp
private val LabelLargeLine = 20.sp
private val LabelSize = 12.sp
private val LabelLine = 16.sp
private val LabelSmallSize = 11.sp
private val LabelSmallLine = 16.sp
private val TightTracking = (-0.01).em
private val CapsTracking = 0.08.em

internal val AppTypography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = Headline,
                fontWeight = FontWeight.Black,
                fontSize = DisplaySize,
                lineHeight = DisplayLine,
            ),
        displayMedium =
            TextStyle(
                fontFamily = Headline,
                fontWeight = FontWeight.Black,
                fontSize = DisplayMediumSize,
                lineHeight = DisplayMediumLine,
                letterSpacing = TightTracking,
            ),
        displaySmall =
            TextStyle(
                fontFamily = Headline,
                fontWeight = FontWeight.Bold,
                fontSize = HeadlineLargeSize,
                lineHeight = HeadlineLargeLine,
                letterSpacing = TightTracking,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = Headline,
                fontWeight = FontWeight.Bold,
                fontSize = HeadlineLargeSize,
                lineHeight = HeadlineLargeLine,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = Headline,
                fontWeight = FontWeight.Bold,
                fontSize = HeadlineSize,
                lineHeight = HeadlineLine,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = Headline,
                fontWeight = FontWeight.Bold,
                fontSize = HeadlineSmallSize,
                lineHeight = HeadlineSmallLine,
            ),
        titleLarge =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.Bold,
                fontSize = TitleLargeSize,
                lineHeight = TitleLargeLine,
            ),
        titleMedium =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = TitleSize,
                lineHeight = TitleLine,
            ),
        titleSmall =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = TitleSmallSize,
                lineHeight = TitleSmallLine,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.Normal,
                fontSize = BodyLargeSize,
                lineHeight = BodyLargeLine,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.Normal,
                fontSize = BodySize,
                lineHeight = BodyLine,
            ),
        bodySmall =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.Normal,
                fontSize = BodySmallSize,
                lineHeight = BodySmallLine,
            ),
        labelLarge =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = LabelLargeSize,
                lineHeight = LabelLargeLine,
            ),
        // Section kickers ("WHO YOU FUND"): small caps-like, widely tracked.
        labelMedium =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.Bold,
                fontSize = LabelSize,
                lineHeight = LabelLine,
                letterSpacing = CapsTracking,
            ),
        labelSmall =
            TextStyle(
                fontFamily = Body,
                fontWeight = FontWeight.Medium,
                fontSize = LabelSmallSize,
                lineHeight = LabelSmallLine,
            ),
    )
