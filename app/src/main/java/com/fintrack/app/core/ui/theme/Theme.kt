package com.fintrack.app.presentation.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Every role is set explicitly: roles left unset fall back to Material's baseline purple palette,
// which showed up as purple tints in dialogs, switches and chips.
private val DarkColorScheme = darkColorScheme(
    primary = FinTrackGreen,
    onPrimary = OnFinTrackGreen,
    primaryContainer = FinTrackGreen.copy(alpha = 0.18f).compositeOn(DarkBackground),
    onPrimaryContainer = FinTrackGreen,
    secondary = FinTrackGreen,
    onSecondary = OnFinTrackGreen,
    secondaryContainer = DarkCardHigh,
    onSecondaryContainer = DarkText,
    tertiary = SpendingTransport,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkBackground,       // Main surface
    onSurface = DarkText,
    // Must not equal any surfaceContainer* colour: Material picks text colour by matching the
    // background against roles in order, and surfaceVariant comes first, so a shared value made
    // all text on sheets and cards the dim secondary grey (onSurfaceVariant)
    surfaceVariant = Color(0xFF222A3B),
    onSurfaceVariant = DarkAccent,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkCard, // Card backgrounds
    surfaceContainer = DarkField,   // Text fields
    surfaceContainerHigh = DarkCardHigh,
    surfaceContainerHighest = DarkCardHigh,
    outline = DarkBorder,
    outlineVariant = DarkDivider,
    error = SpendingBills,          // For expense text
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = FinTrackGreenDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF5E7),
    onPrimaryContainer = Color(0xFF0E4A27),
    secondary = FinTrackGreenDark,
    onSecondary = Color.White,
    secondaryContainer = LightCardHigh,
    onSecondaryContainer = LightText,
    tertiary = SpendingTransport,
    background = LightBackground,
    onBackground = LightText,
    surface = LightBackground,      // Main surface
    onSurface = LightText,
    surfaceVariant = Color(0xFFE6EBF1), // unique value, see the dark scheme
    onSurfaceVariant = LightAccent,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow = LightCard,// Card backgrounds
    surfaceContainer = LightField,  // Text fields
    surfaceContainerHigh = LightCardHigh,
    surfaceContainerHighest = LightCardHigh,
    outline = LightBorder,
    outlineVariant = LightDivider,
    error = Color(0xFFC0392B),      // #E74C3C is 3.8:1 on white; this is 5.4:1
    onError = Color.White
)

private fun Color.compositeOn(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f
    )
}

@Composable
fun FinTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // Status/navigation bar icons must follow the in-app theme, not the phone's: choosing "Light"
    // on a phone in dark mode otherwise leaves white icons on a white background.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography, // From your Type.kt file
        content = content
    )
}
