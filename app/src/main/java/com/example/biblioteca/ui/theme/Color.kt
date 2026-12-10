package com.example.biblioteca.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// =============================================================================
// UNAMAD PALETTE (Emerald Jade + Soft Sky Cerulean + Academic Lavender)
// =============================================================================

// Light Theme Primaries & Accents
val UnamadGreenPrimary = Color(0xFF0F5C48)
val UnamadGreenContainerLight = Color(0xFFD8F3EA)
val UnamadGreenOnContainerLight = Color(0xFF064032)

val LightSecondary = Color(0xFF0284C7)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFE0F2FE)
val LightOnSecondaryContainer = Color(0xFF0C4A6E)

val LightTertiary = Color(0xFF6366F1)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFE0E7FF)
val LightOnTertiaryContainer = Color(0xFF312E81)

// Light Theme Neutrals & Surfaces
val ParchmentLight = Color(0xFFF3F7F6)
val SurfaceWarm = Color(0xFFFFFFFF)
val CardBackgroundLight = Color(0xFFFFFFFF)
val TextPrimaryDark = Color(0xFF0F172A)
val TextSecondaryDark = Color(0xFF475569)
val BorderSubtleLight = Color(0xFFD6E2DD)

// =============================================================================
// DARK THEME (Zero Yellow — Midnight Obsidian + Emerald Mint + Sky Azure + Lavender)
// =============================================================================

val DarkPrimary = Color(0xFF34D399)
val DarkOnPrimary = Color(0xFF04261E)
val DarkPrimaryContainer = Color(0xFF0E3A2F)
val DarkOnPrimaryContainer = Color(0xFFA7F3D0)

val DarkSecondary = Color(0xFF60A5FA)
val DarkOnSecondary = Color(0xFF08203E)
val DarkSecondaryContainer = Color(0xFF172A47)
val DarkOnSecondaryContainer = Color(0xFFBFDBFE)

val DarkTertiary = Color(0xFFA78BFA)
val DarkOnTertiary = Color(0xFF1E1042)
val DarkTertiaryContainer = Color(0xFF271D4A)
val DarkOnTertiaryContainer = Color(0xFFDDD6FE)

val BackgroundDark = Color(0xFF070B14)
val SurfaceDark = Color(0xFF0E1525)
val CardBackgroundDark = Color(0xFF151F33)
val TextPrimaryLight = Color(0xFFF1F5F9)
val TextSecondaryLight = Color(0xFF94A3B8)
val BorderSubtleDark = Color(0xFF26344D)

// Error Tokens
val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF991B1B)

val ErrorDark = Color(0xFFFDA4AF)
val OnErrorDark = Color(0xFF4C0519)
val ErrorContainerDark = Color(0xFF38141E)
val OnErrorContainerDark = Color(0xFFFFE4E6)

// =============================================================================
// ADAPTIVE SEMANTIC STATUS COLORS (Light & Dark - Zero Yellow)
// =============================================================================

data class StatusPalette(
    val bg: Color,
    val text: Color,
    val border: Color
)

data class AdaptiveStatusColors(
    val available: StatusPalette,
    val loan: StatusPalette,
    val overdue: StatusPalette,
    val digital: StatusPalette
)

val LightStatusColors = AdaptiveStatusColors(
    available = StatusPalette(
        bg = Color(0xFFDCFCE7),
        text = Color(0xFF166534),
        border = Color(0xFF86EFAC)
    ),
    loan = StatusPalette(
        bg = Color(0xFFE0F2FE),
        text = Color(0xFF0369A1),
        border = Color(0xFF7DD3FC)
    ),
    overdue = StatusPalette(
        bg = Color(0xFFFEE2E2),
        text = Color(0xFFB91C1C),
        border = Color(0xFFFCA5A5)
    ),
    digital = StatusPalette(
        bg = Color(0xFFEDE9FE),
        text = Color(0xFF5B21B6),
        border = Color(0xFFC4B5FD)
    )
)

val DarkStatusColors = AdaptiveStatusColors(
    available = StatusPalette(
        bg = Color(0xFF0D2F27),
        text = Color(0xFF34D399),
        border = Color(0xFF1B5E4B)
    ),
    loan = StatusPalette(
        bg = Color(0xFF132642),
        text = Color(0xFF7DD3FC),
        border = Color(0xFF1E4B7A)
    ),
    overdue = StatusPalette(
        bg = Color(0xFF38141E),
        text = Color(0xFFFDA4AF),
        border = Color(0xFF881337)
    ),
    digital = StatusPalette(
        bg = Color(0xFF211B3E),
        text = Color(0xFFC4B5FD),
        border = Color(0xFF4C3A8C)
    )
)

val LocalAdaptiveStatusColors = staticCompositionLocalOf { LightStatusColors }

// Backward compatibility dynamic adaptive values
val StatusAvailableBg: Color
    @Composable get() = LocalAdaptiveStatusColors.current.available.bg

val StatusAvailableText: Color
    @Composable get() = LocalAdaptiveStatusColors.current.available.text

val StatusOutBg: Color
    @Composable get() = LocalAdaptiveStatusColors.current.overdue.bg

val StatusOutText: Color
    @Composable get() = LocalAdaptiveStatusColors.current.overdue.text

val StatusLoanBg: Color
    @Composable get() = LocalAdaptiveStatusColors.current.loan.bg

val StatusLoanText: Color
    @Composable get() = LocalAdaptiveStatusColors.current.loan.text

val StatusDigitalBg: Color
    @Composable get() = LocalAdaptiveStatusColors.current.digital.bg

val StatusDigitalText: Color
    @Composable get() = LocalAdaptiveStatusColors.current.digital.text
