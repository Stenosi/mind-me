package com.saveforlater.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.saveforlater.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Palette shared by both themes. */
object NeoPalette {
    val Yellow = Color(0xFFFFD166)
    val Green = Color(0xFF06D6A0)
    val Pink = Color(0xFFFF5C8A)
    val Blue = Color(0xFF4A90E2)
    val Purple = Color(0xFFB07FFF)
    val Orange = Color(0xFFFF7A1A)
    val Lime = Color(0xFFB5E04A)
    val Danger = Color(0xFFE5405E)

    /**
     * The 27 colours offered for collections: 3 rows of 9, picked by hand. Each column is a family (red, orange, yellow,
     * green, aqua, blue, violet, pink, greys); from the top row the colours are soft, vivid and deep, and they differ in
     * character (rosato, rosso, bordeaux), not only in lightness. The middle row is the original vivid palette.
     */
    val Collection = listOf(
        // soft
        Color(0xFFFF9B9B), Color(0xFFFFB88C), Color(0xFFFFE79A), Lime, Color(0xFF8DEBD2),
        Color(0xFF9BD1FF), Color(0xFFD3BCFF), Color(0xFFFFC1D8), Color(0xFFDDDFE4),
        // vivid
        Color(0xFFFF5C5C), Orange, Yellow, Color(0xFF5DBA40), Color(0xFF00C9A7),
        Blue, Purple, Pink, Color(0xFF8B93A1),
        // deep
        Color(0xFF8E1B34), Color(0xFFB5481C), Color(0xFFB7820F), Color(0xFF1E6B3C), Color(0xFF0B6B73),
        Color(0xFF213A8F), Color(0xFF5A2A82), Color(0xFFB8205F), Color(0xFF24272D),
    )

    /** Columns of [Collection] (the picker shows it as 3 rows of this many). */
    const val COLLECTION_COLUMNS = 9

    /** The colour a new collection starts with: the vivid yellow. */
    val CollectionDefault = Yellow

    /** Colours a tag without its own colour is given (picked from its name). They are the first eight of the old collection palette. */
    val TagDefaults = listOf(
        Color(0xFFF5C518), Pink, Purple, Blue, Color(0xFF00C9A7), Color(0xFF5DBA40), Lime, Orange,
    )
}

/** Icons and check marks drawn on a collection colour turn light when the colour's lightness (CIE L*, 0 to 100) is below this. */
const val ICON_LIGHT_BELOW_LSTAR = 60.0

/** The colour for an icon or a check mark on [fill] (a collection colour): white on dark colours, near black on light ones. */
fun onCollectionColor(fill: Color): Color {
    val y = fill.luminance().toDouble()
    val f = if (y > 0.008856) Math.cbrt(y) else 7.787 * y + 16.0 / 116.0
    return if (116.0 * f - 16.0 < ICON_LIGHT_BELOW_LSTAR) Color.White else Color(0xFF111111)
}

/**
 * Tokens that change between the two themes: the light theme is full neo-brutalism
 * (thick black borders, hard offset shadow), the dark theme is flat with thin borders.
 */
data class NeoColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val field: Color,
    val ink: Color,
    val inkMuted: Color,
    val border: Color,
    val shadow: Color,
    val onAccent: Color,
    val accent: Color,
    val danger: Color,
    val borderWidth: androidx.compose.ui.unit.Dp,
    val shadowOffset: androidx.compose.ui.unit.Dp,
)

val LightNeoColors = NeoColors(
    isDark = false,
    background = Color(0xFFF9F9F9),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF1F1F3),
    field = Color(0xFFFAFAFA),
    ink = Color(0xFF111111),
    inkMuted = Color(0xFF5F5F66),
    border = Color(0xFF111111),
    shadow = Color(0xFF111111),
    onAccent = Color(0xFF111111),
    accent = NeoPalette.Yellow,
    danger = NeoPalette.Danger,
    borderWidth = 2.5.dp,
    shadowOffset = 4.dp,
)

val DarkNeoColors = NeoColors(
    isDark = true,
    background = Color(0xFF121316),
    surface = Color(0xFF2D3037),
    surfaceMuted = Color(0xFF3A3E45),
    field = Color(0xFF121316),
    ink = Color(0xFFF4F4F5),
    inkMuted = Color(0xFF9A9DA3),
    border = Color(0xFF454952),
    shadow = Color.Transparent,
    onAccent = Color(0xFF111111),
    accent = NeoPalette.Yellow,
    danger = Color(0xFFFF6B88),
    borderWidth = 1.dp,
    shadowOffset = 0.dp,
)

val LocalNeoColors = staticCompositionLocalOf { LightNeoColors }

/** Mirrors the "Haptic Feedback" setting for components that vibrate on press. */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

object Neo {
    val colors: NeoColors
        @Composable get() = LocalNeoColors.current
}

// Sora (SIL Open Font License, see licenses/Sora-OFL.txt), static files per weight: Medium maps to the closest one.
private val AppFont = FontFamily(
    Font(R.font.sora_regular, FontWeight.Normal),
    Font(R.font.sora_semibold, FontWeight.SemiBold),
    Font(R.font.sora_bold, FontWeight.Bold),
    Font(R.font.sora_extrabold, FontWeight.ExtraBold),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 56.sp),
    headlineMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    labelMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 0.6.sp),
)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun SaveForLaterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val neo = if (darkTheme) DarkNeoColors else LightNeoColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = neo.accent, onPrimary = neo.onAccent,
            background = neo.background, onBackground = neo.ink,
            surface = neo.surface, onSurface = neo.ink,
        )
    } else {
        lightColorScheme(
            primary = neo.accent, onPrimary = neo.onAccent,
            background = neo.background, onBackground = neo.ink,
            surface = neo.surface, onSurface = neo.ink,
        )
    }
    // No ripple anywhere: this style gives feedback through the shadow press and colour changes instead.
    CompositionLocalProvider(
        LocalNeoColors provides neo,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalRippleConfiguration provides null,
    ) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
