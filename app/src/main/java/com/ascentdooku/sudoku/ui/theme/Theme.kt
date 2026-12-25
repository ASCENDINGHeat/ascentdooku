package com.ascentdooku.sudoku.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.data.preferences.AppThemeStyle
import com.ascentdooku.sudoku.data.preferences.DarkModePreference

@Immutable
data class SudokuBoardColors(
    val boardSurface: Color,
    val gridLineThin: Color,
    val gridLineThick: Color,
    val givenText: Color,
    val userText: Color,
    val noteText: Color,
    val selectedCell: Color,
    val peerCell: Color,
    val sameDigitCell: Color,
    val diagonalTint: Color,
    val conflictBg: Color,
    val conflictText: Color,
    val cageBorder: Color,
    val cageLabel: Color,
    val coachPrimaryBg: Color,
    val coachPrimaryBorder: Color,
    val coachSecondaryBg: Color
)

val LocalBoardColors = staticCompositionLocalOf { paperInkLightBoardColors }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val EditorialTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum"),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, fontFeatureSettings = "tnum")
)

private val EditorialShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

private fun buildLightScheme(
    primary: Long, primaryContainer: Long, onPrimaryContainer: Long,
    secondary: Long, secondaryContainer: Long, onSecondaryContainer: Long,
    bg: Long, onBg: Long, surfaceVar: Long, onSurfaceVar: Long, outline: Long, error: Long
): ColorScheme = lightColorScheme(
    primary = Color(primary), onPrimary = Color.White,
    primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary), onSecondary = Color.White,
    secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
    background = Color(bg), onBackground = Color(onBg),
    surface = Color(bg), onSurface = Color(onBg),
    surfaceVariant = Color(surfaceVar), onSurfaceVariant = Color(onSurfaceVar),
    outline = Color(outline), error = Color(error), onError = Color.White
)

private fun buildDarkScheme(
    primary: Long, onPrimary: Long, primaryContainer: Long, onPrimaryContainer: Long,
    secondary: Long, onSecondary: Long, secondaryContainer: Long, onSecondaryContainer: Long,
    bg: Long, surface: Long, onBg: Long, surfaceVar: Long, onSurfaceVar: Long,
    outline: Long, error: Long, onError: Long
): ColorScheme = darkColorScheme(
    primary = Color(primary), onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary), onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
    background = Color(bg), onBackground = Color(onBg),
    surface = Color(surface), onSurface = Color(onBg),
    surfaceVariant = Color(surfaceVar), onSurfaceVariant = Color(onSurfaceVar),
    outline = Color(outline), error = Color(error), onError = Color(onError)
)

private val PaperInkLightScheme = buildLightScheme(
    primary = 0xFF2E5A4C, primaryContainer = 0xFFD2E8DF, onPrimaryContainer = 0xFF0E3026,
    secondary = 0xFF9E5820, secondaryContainer = 0xFFF6DFCA, onSecondaryContainer = 0xFF3E2008,
    bg = 0xFFF7F3EB, onBg = 0xFF1C1B18, surfaceVar = 0xFFEBE4D6, onSurfaceVar = 0xFF4D4840,
    outline = 0xFFB8AEA0, error = 0xFFB23A2B
)

private val SepiaLightScheme = buildLightScheme(
    primary = 0xFF8A4E24, primaryContainer = 0xFFF2D8C2, onPrimaryContainer = 0xFF381A06,
    secondary = 0xFF5D6B47, secondaryContainer = 0xFFDDE5CF, onSecondaryContainer = 0xFF1E2614,
    bg = 0xFFF3E8D4, onBg = 0xFF382B1E, surfaceVar = 0xFFE6D6BA, onSurfaceVar = 0xFF594735,
    outline = 0xFFB59F7E, error = 0xFFA93528
)

private val PaperInkDarkScheme = buildDarkScheme(
    primary = 0xFF84C6AE, onPrimary = 0xFF0A2E23, primaryContainer = 0xFF1D463A, onPrimaryContainer = 0xFFD2E8DF,
    secondary = 0xFFE5A974, onSecondary = 0xFF3E2008, secondaryContainer = 0xFF5A371A, onSecondaryContainer = 0xFFF6DFCA,
    bg = 0xFF161614, surface = 0xFF1C1B18, onBg = 0xFFECE7DF, surfaceVar = 0xFF292723, onSurfaceVar = 0xFFB5AEA2,
    outline = 0xFF575249, error = 0xFFF28B7D, onError = 0xFF4F120A
)

private val MidnightSlateScheme = buildDarkScheme(
    primary = 0xFF60A5FA, onPrimary = 0xFF082447, primaryContainer = 0xFF18365C, onPrimaryContainer = 0xFFD6E8FF,
    secondary = 0xFF34D399, onSecondary = 0xFF043020, secondaryContainer = 0xFF114634, onSecondaryContainer = 0xFFD1FAE5,
    bg = 0xFF0F141B, surface = 0xFF151C26, onBg = 0xFFE9EEF5, surfaceVar = 0xFF1F2937, onSurfaceVar = 0xFF9CA9BC,
    outline = 0xFF46566E, error = 0xFFF87171, onError = 0xFF450A0A
)

private val paperInkLightBoardColors = SudokuBoardColors(
    boardSurface = Color(0xFFFFFDF8), gridLineThin = Color(0xFFCFC6B7), gridLineThick = Color(0xFF2B2823),
    givenText = Color(0xFF1C1B18), userText = Color(0xFF254B3F), noteText = Color(0xFF544F46),
    selectedCell = Color(0xFFC5E3D7), peerCell = Color(0xFFEFEAE0), sameDigitCell = Color(0xFFD8E9E2),
    diagonalTint = Color(0xFFF4ECE0), conflictBg = Color(0xFFFBE1DD), conflictText = Color(0xFFA63224),
    cageBorder = Color(0xFF8C6E4E), cageLabel = Color(0xFF65472A),
    coachPrimaryBg = Color(0xFFFCE9C5), coachPrimaryBorder = Color(0xFFD4881C), coachSecondaryBg = Color(0xFFE0F2EC)
)

private val paperInkDarkBoardColors = SudokuBoardColors(
    boardSurface = Color(0xFF1C1B18), gridLineThin = Color(0xFF38352F), gridLineThick = Color(0xFFA39B8F),
    givenText = Color(0xFFECE7DF), userText = Color(0xFF9ADBC4), noteText = Color(0xFFC4BEB2),
    selectedCell = Color(0xFF234237), peerCell = Color(0xFF262420), sameDigitCell = Color(0xFF263832),
    diagonalTint = Color(0xFF22201C), conflictBg = Color(0xFF4A211C), conflictText = Color(0xFFF79B8E),
    cageBorder = Color(0xFFA88F73), cageLabel = Color(0xFFD9B896),
    coachPrimaryBg = Color(0xFF45361A), coachPrimaryBorder = Color(0xFFE5A974), coachSecondaryBg = Color(0xFF1B3A30)
)

private val sepiaBoardColors = SudokuBoardColors(
    boardSurface = Color(0xFFFAF1E2), gridLineThin = Color(0xFFC9B596), gridLineThick = Color(0xFF3D2E20),
    givenText = Color(0xFF382B1E), userText = Color(0xFF733E19), noteText = Color(0xFF5C4936),
    selectedCell = Color(0xFFEBCFB5), peerCell = Color(0xFFEDE0C9), sameDigitCell = Color(0xFFF0D9C2),
    diagonalTint = Color(0xFFECDEC6), conflictBg = Color(0xFFF7D8D2), conflictText = Color(0xFF9E2E22),
    cageBorder = Color(0xFF7D5D3B), cageLabel = Color(0xFF5E3F20),
    coachPrimaryBg = Color(0xFFF8E0B0), coachPrimaryBorder = Color(0xFFC27814), coachSecondaryBg = Color(0xFFE2E8D5)
)

private val midnightSlateBoardColors = SudokuBoardColors(
    boardSurface = Color(0xFF18202B), gridLineThin = Color(0xFF334154), gridLineThick = Color(0xFF94A8C2),
    givenText = Color(0xFFEFF4FA), userText = Color(0xFF80B9FF), noteText = Color(0xFFB4C2D6),
    selectedCell = Color(0xFF1C3759), peerCell = Color(0xFF202B3A), sameDigitCell = Color(0xFF23364D),
    diagonalTint = Color(0xFF1D2736), conflictBg = Color(0xFF4B1E24), conflictText = Color(0xFFF87171),
    cageBorder = Color(0xFF8EA7C4), cageLabel = Color(0xFFBFD4EC),
    coachPrimaryBg = Color(0xFF473718), coachPrimaryBorder = Color(0xFFF59E0B), coachSecondaryBg = Color(0xFF153830)
)

private fun dynamicBoardColors(scheme: ColorScheme, useDark: Boolean): SudokuBoardColors {
    val surface = scheme.surface
    return SudokuBoardColors(
        boardSurface = surface,
        gridLineThin = scheme.outline.copy(alpha = if (useDark) 0.55f else 0.45f).compositeOver(surface),
        gridLineThick = scheme.onSurface.copy(alpha = if (useDark) 0.72f else 0.85f).compositeOver(surface),
        givenText = scheme.onSurface,
        userText = scheme.primary,
        noteText = scheme.onSurfaceVariant,
        selectedCell = scheme.primaryContainer,
        peerCell = scheme.surfaceVariant.copy(alpha = if (useDark) 0.65f else 0.6f).compositeOver(surface),
        sameDigitCell = scheme.primaryContainer.copy(alpha = if (useDark) 0.65f else 0.6f).compositeOver(surface),
        diagonalTint = scheme.secondaryContainer.copy(alpha = 0.25f).compositeOver(surface),
        conflictBg = scheme.errorContainer,
        conflictText = scheme.onErrorContainer,
        cageBorder = scheme.secondary.copy(alpha = 0.75f).compositeOver(surface),
        cageLabel = scheme.secondary,
        coachPrimaryBg = scheme.tertiaryContainer,
        coachPrimaryBorder = scheme.tertiary,
        coachSecondaryBg = scheme.secondaryContainer.copy(alpha = 0.7f).compositeOver(surface)
    )
}

@Composable
fun AscentDookuTheme(
    themeStyle: AppThemeStyle,
    darkMode: DarkModePreference,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (darkMode) {
        DarkModePreference.SYSTEM -> systemDark
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }

    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    val colorScheme = when (themeStyle) {
        AppThemeStyle.PAPER_INK -> if (useDark) PaperInkDarkScheme else PaperInkLightScheme
        AppThemeStyle.MIDNIGHT_SLATE -> MidnightSlateScheme
        AppThemeStyle.SEPIA -> if (useDark) PaperInkDarkScheme else SepiaLightScheme
        AppThemeStyle.DYNAMIC_YOU -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (useDark) PaperInkDarkScheme else PaperInkLightScheme
        }
    }

    val boardColors = when {
        themeStyle == AppThemeStyle.MIDNIGHT_SLATE -> midnightSlateBoardColors
        themeStyle == AppThemeStyle.DYNAMIC_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            dynamicBoardColors(colorScheme, useDark)
        useDark -> paperInkDarkBoardColors
        themeStyle == AppThemeStyle.SEPIA -> sepiaBoardColors
        else -> paperInkLightBoardColors
    }

    CompositionLocalProvider(
        LocalBoardColors provides boardColors,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EditorialTypography,
            shapes = EditorialShapes,
            content = content
        )
    }
}
