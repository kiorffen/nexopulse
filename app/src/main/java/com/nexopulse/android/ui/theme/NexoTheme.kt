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
 * NexoPulse 主题 ID（1:1 同步 NexoGrip / NexoSpeed 4 套哑光低饱和工业色板）
 */
enum class NexoThemeId(
    val storageKey: String,
    val displayName: String,
    val note: String,
    val isDark: Boolean
) {
    SLATE_TEAL("slate-teal", "石板青", "冷峻克制工业哑光", true),
    SAGE_CHARCOAL("sage-charcoal", "炭墨松绿", "低饱和松绿", true),
    WARM_CLAY("warm-clay", "暖陶灰黑", "哑光黑胶暖灰", true),
    MONO_PAPER("mono-paper", "浅岩极简", "纸感哑光浅色", false);

    companion object {
        fun fromKey(key: String?): NexoThemeId =
            entries.firstOrNull { it.storageKey == key } ?: SLATE_TEAL
    }
}

/**
 * 哑光低饱和语义色板
 */
@Immutable
data class NexoColors(
    val id: NexoThemeId,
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
    val barTrack: Color,
    // Logo 专属色板（随主题动态切换）
    val logoTile: Color,
    val logoBorder: Color,
    val logoPrimary: Color,
    val logoAccent: Color,
    val logoMuted: Color
)

/** 默认暗黑：石板青 (Slate Teal) — 1:1 复用 NexoGrip / NexoSpeed */
val SlateTealColors = NexoColors(
    id = NexoThemeId.SLATE_TEAL,
    isDark = true,
    appBg = Color(0xFF14181D),
    titlebarBg = Color(0xFF181D23),
    surfaceBg = Color(0xFF20272F),
    elevatedBg = Color(0xFF262F39),
    border = Color(0xFF2D353E),
    borderStrong = Color(0xFF3A444F),
    accent = Color(0xFF5EA6A0),
    accentSoft = Color(0x285EA6A0),
    green = Color(0xFF63A682),
    greenSoft = Color(0x2463A682),
    purple = Color(0xFF8E9AA7),
    purpleSoft = Color(0x248E9AA7),
    amber = Color(0xFFC99A54),
    amberSoft = Color(0x24C99A54),
    red = Color(0xFFC86D6D),
    redSoft = Color(0x24C86D6D),
    textPrimary = Color(0xFFE6EAEE),
    textMuted = Color(0xFF8E9AA7),
    barTrack = Color(0x298E9AA7),
    logoTile = Color(0xFF1A1F24),
    logoBorder = Color(0xFF2D353E),
    logoPrimary = Color(0xFFE6EAEE),
    logoAccent = Color(0xFF5EA6A0),
    logoMuted = Color(0xFF5E6A77)
)

/** 暗黑备选：炭墨松绿 (Sage Charcoal) */
val SageCharcoalColors = NexoColors(
    id = NexoThemeId.SAGE_CHARCOAL,
    isDark = true,
    appBg = Color(0xFF131715),
    titlebarBg = Color(0xFF171C19),
    surfaceBg = Color(0xFF1F2622),
    elevatedBg = Color(0xFF252E29),
    border = Color(0xFF2C3530),
    borderStrong = Color(0xFF39453E),
    accent = Color(0xFF6FA882),
    accentSoft = Color(0x286FA882),
    green = Color(0xFF6FA882),
    greenSoft = Color(0x246FA882),
    purple = Color(0xFF8D9C92),
    purpleSoft = Color(0x248D9C92),
    amber = Color(0xFFC69E57),
    amberSoft = Color(0x24C69E57),
    red = Color(0xFFC76E6A),
    redSoft = Color(0x24C76E6A),
    textPrimary = Color(0xFFE4E9E6),
    textMuted = Color(0xFF8D9C92),
    barTrack = Color(0x298D9C92),
    logoTile = Color(0xFF181C1A),
    logoBorder = Color(0xFF2C332F),
    logoPrimary = Color(0xFFE4E8E5),
    logoAccent = Color(0xFF6FA882),
    logoMuted = Color(0xFF5F6B63)
)

/** 暗黑备选：暖陶灰黑 (Warm Clay) */
val WarmClayColors = NexoColors(
    id = NexoThemeId.WARM_CLAY,
    isDark = true,
    appBg = Color(0xFF161412),
    titlebarBg = Color(0xFF1B1816),
    surfaceBg = Color(0xFF24211D),
    elevatedBg = Color(0xFF2B2722),
    border = Color(0xFF34302C),
    borderStrong = Color(0xFF423D37),
    accent = Color(0xFFC97B5D),
    accentSoft = Color(0x28C97B5D),
    green = Color(0xFF7AA27E),
    greenSoft = Color(0x247AA27E),
    purple = Color(0xFF9C938A),
    purpleSoft = Color(0x249C938A),
    amber = Color(0xFFCFA059),
    amberSoft = Color(0x24CFA059),
    red = Color(0xFFCD6D68),
    redSoft = Color(0x24CD6D68),
    textPrimary = Color(0xFFECE8E2),
    textMuted = Color(0xFF9C938A),
    barTrack = Color(0x299C938A),
    logoTile = Color(0xFF1D1B19),
    logoBorder = Color(0xFF34302C),
    logoPrimary = Color(0xFFECE8E2),
    logoAccent = Color(0xFFC97B5D),
    logoMuted = Color(0xFF6E655E)
)

/** 默认白色：浅岩极简 (Mono Paper) — 1:1 复用 NexoGrip / NexoSpeed */
val MonoPaperColors = NexoColors(
    id = NexoThemeId.MONO_PAPER,
    isDark = false,
    appBg = Color(0xFFF5F4F0),
    titlebarBg = Color(0xFFECEAE4),
    surfaceBg = Color(0xFFFFFFFF),
    elevatedBg = Color(0xFFEFEDE8),
    border = Color(0xFFD6D3CB),
    borderStrong = Color(0xFFC4C0B7),
    accent = Color(0xFF3E7C78),
    accentSoft = Color(0x1F3E7C78),
    green = Color(0xFF3C7E5D),
    greenSoft = Color(0x1F3C7E5D),
    purple = Color(0xFF5C636A),
    purpleSoft = Color(0x1A5C636A),
    amber = Color(0xFFA67428),
    amberSoft = Color(0x1FA67428),
    red = Color(0xFFB04848),
    redSoft = Color(0x1FB04848),
    textPrimary = Color(0xFF1F2328),
    textMuted = Color(0xFF5C636A),
    barTrack = Color(0x265C636A),
    logoTile = Color(0xFFF1F0EC),
    logoBorder = Color(0xFFD6D3CB),
    logoPrimary = Color(0xFF1F2328),
    logoAccent = Color(0xFF3E7C78),
    logoMuted = Color(0xFF9CA0A4)
)

val ALL_NEXO_THEMES: List<NexoColors> = listOf(
    SlateTealColors,
    SageCharcoalColors,
    WarmClayColors,
    MonoPaperColors
)

fun colorsForTheme(id: NexoThemeId): NexoColors = when (id) {
    NexoThemeId.SLATE_TEAL -> SlateTealColors
    NexoThemeId.SAGE_CHARCOAL -> SageCharcoalColors
    NexoThemeId.WARM_CLAY -> WarmClayColors
    NexoThemeId.MONO_PAPER -> MonoPaperColors
}

val LocalNexoColors = staticCompositionLocalOf { SlateTealColors }

object NexoTheme {
    val colors: NexoColors
        @Composable get() = LocalNexoColors.current
}

@Composable
fun NexoPulseTheme(
    themeId: NexoThemeId,
    content: @Composable () -> Unit
) {
    val palette = colorsForTheme(themeId)
    val m3Scheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF0F1717),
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
            onPrimary = Color(0xFFF7FBFA),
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
