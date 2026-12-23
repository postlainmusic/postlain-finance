package com.postlain.finance.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

enum class GlassTier { HIGH, MEDIUM, LOW }

/**
 * Restrained architectural palette inspired by Apple Wallet & Mercury.
 * Depth comes from whitespace, typography, and hairline dividers — not purple gradients or stacked glass cards.
 */
@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val canvas: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val borderTopLeft: Color,
    val borderBottomRight: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkSubtle: Color,
    val accent: Color,
    val accent2: Color,
    val accentSoft: Color,
    val emerald: Color,
    val emeraldSoft: Color,
    val gold: Color,
    val goldSoft: Color,
    val titanium: Color,
    val coral: Color,
    val coralSoft: Color,
    val cyan: Color,
    val cyanSoft: Color,
    val divider: Color,
    val onAccent: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color
) {
    val metallicBrush: Brush
        get() = Brush.linearGradient(listOf(accent, accent))

    val heroCardBrush: Brush
        get() = Brush.linearGradient(listOf(surface1, surface1))
}

val ObsidianGlass = GlassPalette(
    isDark = true,
    isAmoled = false,
    canvas = Color(0xFF0A0B0D),
    glowPrimary = Color(0xFF101318),
    glowSecondary = Color(0xFF0D0F13),
    surface1 = Color(0xFF14161B),
    surface2 = Color(0xFF1B1E25),
    surface3 = Color(0xFF232730),
    borderTopLeft = Color(0x1EFFFFFF),
    borderBottomRight = Color(0x10FFFFFF),
    ink = Color(0xFFF5F6F8),
    inkMuted = Color(0xFF949BA8),
    inkSubtle = Color(0xFF606774),
    accent = Color(0xFF4F8CFF),
    accent2 = Color(0xFF94A3B8),
    accentSoft = Color(0x1F4F8CFF),
    emerald = Color(0xFF32D583),
    emeraldSoft = Color(0x1A32D583),
    gold = Color(0xFFF0B429),
    goldSoft = Color(0x1AF0B429),
    titanium = Color(0xFFD0D5DD),
    coral = Color(0xFFF97066),
    coralSoft = Color(0x1AF97066),
    cyan = Color(0xFF36BFFA),
    cyanSoft = Color(0x1A36BFFA),
    divider = Color(0x14FFFFFF),
    onAccent = Color(0xFFFFFFFF),
    heroStart = Color(0xFF14161B),
    heroMid = Color(0xFF14161B),
    heroEnd = Color(0xFF14161B)
)

val AmoledGlass = ObsidianGlass.copy(
    isAmoled = true,
    canvas = Color(0xFF000000),
    glowPrimary = Color(0xFF000000),
    glowSecondary = Color(0xFF000000),
    surface1 = Color(0xFF0D0E12),
    surface2 = Color(0xFF15171D),
    surface3 = Color(0xFF1E2129),
    heroStart = Color(0xFF0D0E12),
    heroMid = Color(0xFF0D0E12),
    heroEnd = Color(0xFF0D0E12)
)

val PorcelainGlass = GlassPalette(
    isDark = false,
    isAmoled = false,
    canvas = Color(0xFFF7F7F9),
    glowPrimary = Color(0xFFF2F3F7),
    glowSecondary = Color(0xFFF7F7F9),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF0F1F5),
    surface3 = Color(0xFFE5E7EE),
    borderTopLeft = Color(0x14111214),
    borderBottomRight = Color(0x14111214),
    ink = Color(0xFF111214),
    inkMuted = Color(0xFF5F6570),
    inkSubtle = Color(0xFF8C929E),
    accent = Color(0xFF2563EB),
    accent2 = Color(0xFF475569),
    accentSoft = Color(0x142563EB),
    emerald = Color(0xFF12965A),
    emeraldSoft = Color(0x1412965A),
    gold = Color(0xFFB7791F),
    goldSoft = Color(0x14B7791F),
    titanium = Color(0xFF475467),
    coral = Color(0xFFD92D20),
    coralSoft = Color(0x14D92D20),
    cyan = Color(0xFF0284C7),
    cyanSoft = Color(0x140284C7),
    divider = Color(0x12111214),
    onAccent = Color(0xFFFFFFFF),
    heroStart = Color(0xFFFFFFFF),
    heroMid = Color(0xFFFFFFFF),
    heroEnd = Color(0xFFFFFFFF)
)

val LocalGlassPalette = staticCompositionLocalOf { ObsidianGlass }
val LocalGlassTier = staticCompositionLocalOf { GlassTier.MEDIUM }
