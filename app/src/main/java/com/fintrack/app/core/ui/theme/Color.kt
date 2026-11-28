package com.fintrack.app.presentation.ui.theme

import androidx.compose.ui.graphics.Color

// --- From your design ---
val FinTrackGreen = Color(0xFF2ECC71) // "primary": "#2ECC71" - brand accent (charts, fills, dark-theme primary)

// Deeper brand green used as the light-theme primary: white text on #2ECC71 is only ~2:1
// contrast, on this shade it is ~4.8:1 (WCAG AA). Dark text on #2ECC71 is used in the dark theme.
val FinTrackGreenDark = Color(0xFF1E8449)
val OnFinTrackGreen = Color(0xFF07210F)

// Light Theme
val LightBackground = Color(0xFFFFFFFF) // "background-light": "#FFFFFF"
val LightCard = Color(0xFFFFFFFF)       // "card-light": "#FFFFFF"
val LightText = Color(0xFF101622)       // "text-light": "#101622"
val LightAccent = Color(0xFF5F6B7A)     // secondary text; was #95A5A6 (2.6:1 on white, below WCAG AA)
val LightField = Color(0xFFF4F6F9)      // "field-light": "#F4F6F9"
val LightBorder = Color(0xFFC3CCD6)     // field outlines; was #E0E6ED (too faint to see the field edge)
val LightDivider = Color(0xFFE0E6ED)

// Dark Theme
val DarkBackground = Color(0xFF101622) // "background-dark": "#101622"
val DarkCard = Color(0xFF1C2433)       // "card-dark": "#1C2433"
val DarkText = Color(0xFFE0E0E0)       // "text-dark": "#E0E0E0"
val DarkAccent = Color(0xFF9DA6B9)     // "accent-dark": "#9DA6B9"
val DarkField = Color(0xFF1C1F27)      // "field-dark": "#1C1F27"
val DarkBorder = Color(0xFF4A5468)      // field outlines
val DarkDivider = Color(0xFF2C3444)
val DarkCardHigh = Color(0xFF252E40)    // dialogs, raised surfaces
val LightCardHigh = Color(0xFFEEF1F5)

// New Colors
val SpendingFood = Color(0xFFF39C12)
val SpendingTransport = Color(0xFF3498DB)
val SpendingShopping = Color(0xFF9B59B6)
val SpendingBills = Color(0xFFE74C3C) // Also good for "expense" text