package com.ascentdooku.sudoku.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

val LocalBoardColors = staticCompositionLocalOf {
    paperInkLightBoardColors
}

private val PaperInkLightScheme = lightColorScheme(
    primary = Color(0xFF2E5A4C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2E8DF),
    onPrimaryContainer = Color(0xFF0E3026),
    secondary = Color(0xFFB3682B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6DFCA),
    onSecondaryContainer = Color(0xFF3E2008),
    background = Color(0xFFF7F3EB),
    onBackground = Color(0xFF1C1B18),
    surface = Color(0xFFF7F3EB),
    onSurface = Color(0xFF1C1B18),
    surfaceVariant = Color(0xFFEBE4D6),
    onSurfaceVariant = Color(0xFF534E45),
    outline = Color(0xFFC8BFB0),
    error = Color(0xFFC24B3B),
    onError = Color(0xFFFFFFFF)
)

private val PaperInkDarkScheme = darkColorScheme(
    primary = Color(0xFF84C6AE),
    onPrimary = Color(0xFF0A2E23),
    primaryContainer = Color(0xFF1D463A),
    onPrimaryContainer = Color(0xFFD2E8DF),
    secondary = Color(0xFFE5A974),
    onSecondary = Color(0xFF3E2008),
    secondaryContainer = Color(0xFF5A371A),
    onSecondaryContainer = Color(0xFFF6DFCA),
    background = Color(0xFF161614),
    onBackground = Color(0xFFECE7DF),
    surface = Color(0xFF1C1B18),
    onSurface = Color(0xFFECE7DF),
    surfaceVariant = Color(0xFF292723),
    onSurfaceVariant = Color(0xFFB5AEA2),
    outline = Color(0xFF47433B),
    error = Color(0xFFF28B7D),
    onError = Color(0xFF4F120A)
)

private val MidnightSlateScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF082447),
    primaryContainer = Color(0xFF18365C),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF043020),
    secondaryContainer = Color(0xFF114634),
    onSecondaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF0F141B),
    onBackground = Color(0xFFE9EEF5),
    surface = Color(0xFF151C26),
    onSurface = Color(0xFFE9EEF5),
    surfaceVariant = Color(0xFF1F2937),
    onSurfaceVariant = Color(0xFF9CA9BC),
    outline = Color(0xFF354357),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val SepiaLightScheme = lightColorScheme(
    primary = Color(0xFF8A4E24),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF2D8C2),
    onPrimaryContainer = Color(0xFF381A06),
    secondary = Color(0xFF5D6B47),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE5CF),
    onSecondaryContainer = Color(0xFF1E2614),
    background = Color(0xFFF3E8D4),
    onBackground = Color(0xFF382B1E),
    surface = Color(0xFFF3E8D4),
    onSurface = Color(0xFF382B1E),
    surfaceVariant = Color(0xFFE6D6BA),
    onSurfaceVariant = Color(0xFF665340),
    outline = Color(0xFFC2AD8E),
    error = Color(0xFFB83E30),
    onError = Color(0xFFFFFFFF)
)

private val paperInkLightBoardColors = SudokuBoardColors(
    boardSurface = Color(0xFFFFFDF8),
    gridLineThin = Color(0xFFD7CFC1),
    gridLineThick = Color(0xFF2B2823),
    givenText = Color(0xFF1C1B18),
    userText = Color(0xFF2E5A4C),
    noteText = Color(0xFF6B655B),
    selectedCell = Color(0xFFC5E3D7),
    peerCell = Color(0xFFEFEAE0),
    sameDigitCell = Color(0xFFD8E9E2),
    diagonalTint = Color(0xFFF4ECE0),
    conflictBg = Color(0xFFFBE1DD),
    conflictText = Color(0xFFC24B3B),
    cageBorder = Color(0xFF8C6E4E),
    cageLabel = Color(0xFF6E5032),
    coachPrimaryBg = Color(0xFFFCE9C5),
    coachPrimaryBorder = Color(0xFFD4881C),
    coachSecondaryBg = Color(0xFFE0F2EC)
)

private val sepiaBoardColors = SudokuBoardColors(
    boardSurface = Color(0xFFFAF1E2),
    gridLineThin = Color(0xFFD5C3A8),
    gridLineThick = Color(0xFF3D2E20),
    givenText = Color(0xFF382B1E),
    userText = Color(0xFF8A4E24),
    noteText = Color(0xFF78624B),
    selectedCell = Color(0xFFEBCFB5),
    peerCell = Color(0xFFEDE0C9),
    sameDigitCell = Color(0xFFF0D9C2),
    diagonalTint = Color(0xFFECDEC6),
    conflictBg = Color(0xFFF7D8D2),
    conflictText = Color(0xFFB83E30),
    cageBorder = Color(0xFF7D5D3B),
    cageLabel = Color(0xFF5E3F20),
    coachPrimaryBg = Color(0xFFF8E0B0),
    coachPrimaryBorder = Color(0xFFC27814),
    coachSecondaryBg = Color(0xFFE2E8D5)
)

private val darkBoardColors = SudokuBoardColors(
    boardSurface = Color(0xFF18202B),
    gridLineThin = Color(0xFF2E3A4B),
    gridLineThick = Color(0xFF8FA3BD),
    givenText = Color(0xFFEFF4FA),
    userText = Color(0xFF60A5FA),
    noteText = Color(0xFF9AA8BC),
    selectedCell = Color(0xFF1F3E66),
    peerCell = Color(0xFF202B3A),
    sameDigitCell = Color(0xFF253C57),
    diagonalTint = Color(0xFF1D2736),
    conflictBg = Color(0xFF4B1E24),
    conflictText = Color(0xFFF87171),
    cageBorder = Color(0xFF8EA7C4),
    cageLabel = Color(0xFFBFD4EC),
    coachPrimaryBg = Color(0xFF473718),
    coachPrimaryBorder = Color(0xFFF59E0B),
    coachSecondaryBg = Color(0xFF153830)
)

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
    val colorScheme = when (themeStyle) {
        AppThemeStyle.PAPER_INK -> if (useDark) PaperInkDarkScheme else PaperInkLightScheme
        AppThemeStyle.MIDNIGHT_SLATE -> MidnightSlateScheme
        AppThemeStyle.SEPIA -> if (useDark) PaperInkDarkScheme else SepiaLightScheme
        AppThemeStyle.DYNAMIC_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (useDark) PaperInkDarkScheme else PaperInkLightScheme
            }
        }
    }

    val boardColors = when {
        themeStyle == AppThemeStyle.MIDNIGHT_SLATE || useDark -> darkBoardColors
        themeStyle == AppThemeStyle.SEPIA -> sepiaBoardColors
        else -> paperInkLightBoardColors
    }

    CompositionLocalProvider(LocalBoardColors provides boardColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
