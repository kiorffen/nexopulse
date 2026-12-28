package com.nexopulse.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * NexoPulse 双主题语义色板（严格对齐桌面端 NexoBento themes/presets.ts）
 */
@Immutable
data class NexoColors(
    val isDark: Boolean,
    val appBg: Color,
    val titlebarBg: Color,
    val surfaceBg: Color,
    val elevatedBg: Color,
    val border: Color,
    val borderStrong: Color,
    val accent: Color,
    val accentSoft: Color,
    val green: Color,
    val greenSoft: Color,
    val purple: Color,
    val purpleSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val red: Color,
    val redSoft: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val barTrack: Color
)

/** 暗黑默认：Midnight Aurora */
val MidnightAuroraColors = NexoColors(
    isDark = true,
    appBg = Color(0xFF0B0F1A),
    titlebarBg = Color(0xFF090D16),
    surfaceBg = Color(0xFF111827),
    elevatedBg = Color(0xFF161F33),
    border = Color(0x2494A3B8),
    borderStrong = Color(0x3D94A3B8),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0x2938BDF8),
    green = Color(0xFF34D399),
    greenSoft = Color(0x2434D399),
    purple = Color(0xFFA78BFA),
    purpleSoft = Color(0x29A78BFA),
    amber = Color(0xFFFBBF24),
    amberSoft = Color(0x24FBBF24),
    red = Color(0xFFF87171),
    redSoft = Color(0x24F87171),
    textPrimary = Color(0xFFE2E8F0),
    textMuted = Color(0xFF7F8EA3),
    barTrack = Color(0x2494A3B8)
)

/** 白色主题：Daylight Paper */
val DaylightPaperColors = NexoColors(
    isDark = false,
    appBg = Color(0xFFF6F8FB),
    titlebarBg = Color(0xFFEDF1F7),
    surfaceBg = Color(0xFFFFFFFF),
    elevatedBg = Color(0xFFE9EFF6),
    border = Color(0x1C0F172A),
    borderStrong = Color(0x2E0F172A),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0x1F0284C7),
    green = Color(0xFF059669),
    greenSoft = Color(0x1F059669),
    purple = Color(0xFF7C3AED),
    purpleSoft = Color(0x1F7C3AED),
    amber = Color(0xFFD97706),
    amberSoft = Color(0x1FD97706),
    red = Color(0xFFDC2626),
    redSoft = Color(0x1FDC2626),
    textPrimary = Color(0xFF0F172A),
    textMuted = Color(0xFF64748B),
    barTrack = Color(0x170F172A)
)

val LocalNexoColors = staticCompositionLocalOf { MidnightAuroraColors }

object NexoTheme {
    val colors: NexoColors
        @Composable get() = LocalNexoColors.current
}

@Composable
fun NexoPulseTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) MidnightAuroraColors else DaylightPaperColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF06101B),
            background = palette.appBg,
            onBackground = palette.textPrimary,
            surface = palette.surfaceBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.elevatedBg,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            background = palette.appBg,
            onBackground = palette.textPrimary,
            surface = palette.surfaceBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.elevatedBg,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border
        )
    }

    CompositionLocalProvider(LocalNexoColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
