package org.chifinanzi.shared.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// The app's own palette: ink indigo on warm paper (a civic, printed-leaflet feel), never red, amber or green,
// which belong to the traffic lights alone. Dynamic color is off so the lights always mean the same thing.

private val InkIndigo = Color(0xFF2A2E7A)
private val InkIndigoLight = Color(0xFFBFC2FF)
private val IndigoContainer = Color(0xFFDFE0FF)
private val IndigoContainerDark = Color(0xFF33378A)
private val OnIndigoContainer = Color(0xFF0E1155)
private val OnIndigoContainerDark = Color(0xFFE0E0FF)
private val OnInkIndigoLight = Color(0xFF1A1E66)

private val Slate = Color(0xFF4F5368)
private val SlateLight = Color(0xFFC5C6DA)
private val SlateContainer = Color(0xFFE2E3F2)
private val SlateContainerDark = Color(0xFF3B3E52)
private val OnSlateContainer = Color(0xFF1A1C2B)
private val OnSlateContainerDark = Color(0xFFE2E3F2)
private val OnSlateLight = Color(0xFF2D3040)

private val Plum = Color(0xFF6A4C93)
private val PlumLight = Color(0xFFD7BBFF)
private val PlumContainer = Color(0xFFEDDCFF)
private val PlumContainerDark = Color(0xFF52357A)
private val OnPlumContainer = Color(0xFF250A4A)
private val OnPlumContainerDark = Color(0xFFEDDCFF)
private val OnPlumLight = Color(0xFF3B1F62)

private val ErrorRed = Color(0xFFB3261E)
private val ErrorRedLight = Color(0xFFFFB4AB)
private val ErrorContainer = Color(0xFFFCE4E1)
private val ErrorContainerDark = Color(0xFF8C1D18)
private val OnErrorContainer = Color(0xFF410002)
private val OnErrorContainerDark = Color(0xFFFFDAD6)
private val OnErrorLight = Color(0xFF690005)

private val Paper = Color(0xFFF8F6F1)
private val PaperLowest = Color(0xFFFFFFFF)
private val PaperLow = Color(0xFFF3F0E9)
private val PaperMid = Color(0xFFEEEAE2)
private val PaperHigh = Color(0xFFE8E4DC)
private val PaperHighest = Color(0xFFE2DED5)
private val PaperVariant = Color(0xFFE6E2D9)
private val Ink = Color(0xFF1B1B21)
private val InkSoft = Color(0xFF4A4740)
private val PaperOutline = Color(0xFF7A766C)
private val PaperOutlineVariant = Color(0xFFCFCAC0)

private val Night = Color(0xFF131317)
private val NightLowest = Color(0xFF0E0E12)
private val NightLow = Color(0xFF1B1B20)
private val NightMid = Color(0xFF1F1F24)
private val NightHigh = Color(0xFF2A292F)
private val NightHighest = Color(0xFF35343A)
private val NightVariant = Color(0xFF47464F)
private val Moon = Color(0xFFE5E1E8)
private val MoonSoft = Color(0xFFC8C5D0)
private val NightOutline = Color(0xFF918F9A)

internal val DayScheme =
    lightColorScheme(
        primary = InkIndigo,
        onPrimary = Color.White,
        primaryContainer = IndigoContainer,
        onPrimaryContainer = OnIndigoContainer,
        inversePrimary = InkIndigoLight,
        secondary = Slate,
        onSecondary = Color.White,
        secondaryContainer = SlateContainer,
        onSecondaryContainer = OnSlateContainer,
        tertiary = Plum,
        onTertiary = Color.White,
        tertiaryContainer = PlumContainer,
        onTertiaryContainer = OnPlumContainer,
        error = ErrorRed,
        onError = Color.White,
        errorContainer = ErrorContainer,
        onErrorContainer = OnErrorContainer,
        background = Paper,
        onBackground = Ink,
        surface = Paper,
        onSurface = Ink,
        surfaceVariant = PaperVariant,
        onSurfaceVariant = InkSoft,
        surfaceTint = InkIndigo,
        surfaceBright = Paper,
        surfaceDim = PaperHighest,
        surfaceContainerLowest = PaperLowest,
        surfaceContainerLow = PaperLow,
        surfaceContainer = PaperMid,
        surfaceContainerHigh = PaperHigh,
        surfaceContainerHighest = PaperHighest,
        outline = PaperOutline,
        outlineVariant = PaperOutlineVariant,
        inverseSurface = NightHigh,
        inverseOnSurface = Moon,
    )

internal val NightScheme =
    darkColorScheme(
        primary = InkIndigoLight,
        onPrimary = OnInkIndigoLight,
        primaryContainer = IndigoContainerDark,
        onPrimaryContainer = OnIndigoContainerDark,
        inversePrimary = InkIndigo,
        secondary = SlateLight,
        onSecondary = OnSlateLight,
        secondaryContainer = SlateContainerDark,
        onSecondaryContainer = OnSlateContainerDark,
        tertiary = PlumLight,
        onTertiary = OnPlumLight,
        tertiaryContainer = PlumContainerDark,
        onTertiaryContainer = OnPlumContainerDark,
        error = ErrorRedLight,
        onError = OnErrorLight,
        errorContainer = ErrorContainerDark,
        onErrorContainer = OnErrorContainerDark,
        background = Night,
        onBackground = Moon,
        surface = Night,
        onSurface = Moon,
        surfaceVariant = NightVariant,
        onSurfaceVariant = MoonSoft,
        surfaceTint = InkIndigoLight,
        surfaceBright = NightHighest,
        surfaceDim = Night,
        surfaceContainerLowest = NightLowest,
        surfaceContainerLow = NightLow,
        surfaceContainer = NightMid,
        surfaceContainerHigh = NightHigh,
        surfaceContainerHighest = NightHighest,
        outline = NightOutline,
        outlineVariant = NightVariant,
        inverseSurface = Moon,
        inverseOnSurface = NightHigh,
    )

/**
 * One traffic-light color: [strong] for the badge fill (with [onStrong] on it), [container] for a tinted
 * background (with [onContainer] text). All pairs reach at least WCAG AA (4.5:1) in both themes.
 */
@Immutable
data class LightTone(
    val strong: Color,
    val onStrong: Color,
    val container: Color,
    val onContainer: Color,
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

internal val DayLights =
    LightColors(
        red = LightTone(Color(0xFFB3261E), Color.White, Color(0xFFFCE4E1), Color(0xFF7A1410)),
        amber = LightTone(Color(0xFF8A5300), Color.White, Color(0xFFFFE8C7), Color(0xFF5C3700)),
        green = LightTone(Color(0xFF1E6B34), Color.White, Color(0xFFDCF2DF), Color(0xFF0E4220)),
        grey = LightTone(Color(0xFF5F6368), Color.White, Color(0xFFE8E6E1), Color(0xFF3A3A3D)),
    )

internal val NightLights =
    LightColors(
        red = LightTone(Color(0xFFFFB4AB), Color(0xFF690005), Color(0xFF5C1310), Color(0xFFFFDAD5)),
        amber = LightTone(Color(0xFFFFB95C), Color(0xFF462A00), Color(0xFF4D3000), Color(0xFFFFDDB3)),
        green = LightTone(Color(0xFF7EDB91), Color(0xFF003915), Color(0xFF0E4A22), Color(0xFFA8F5B5)),
        grey = LightTone(Color(0xFFC4C6CC), Color(0xFF2E3035), Color(0xFF34353A), Color(0xFFE1E2E8)),
    )
