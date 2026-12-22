package com.postlain.finance.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class GlassTier { HIGH, MEDIUM, LOW }

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val canvas: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val surface1: Color,
    val surface2: Color,
    val borderTopLeft: Color,
    val borderBottomRight: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkSubtle: Color,
    val emerald: Color,
    val emeraldSoft: Color,
    val gold: Color,
    val goldSoft: Color,
    val titanium: Color,
    val coral: Color,
    val divider: Color,
    val onAccent: Color
)

val ObsidianGlass = GlassPalette(
    isDark = true,
    isAmoled = false,
    canvas = Color(0xFF0B0D10),
    glowPrimary = Color(0xFF0F261F),
    glowSecondary = Color(0xFF151C24),
    surface1 = Color(0x12FFFFFF),       // ~7% frosted white
    surface2 = Color(0x1CFFFFFF),       // ~11% elevated glass
    borderTopLeft = Color(0x36FFFFFF),
    borderBottomRight = Color(0x0AFFFFFF),
    ink = Color(0xFFF3F5F7),
    inkMuted = Color(0xFFA9B2BC),
    inkSubtle = Color(0xFF6D7681),
    emerald = Color(0xFF2ED18B),
    emeraldSoft = Color(0xFF123629),
    gold = Color(0xFFD8B982),
    goldSoft = Color(0xFF2D2518),
    titanium = Color(0xFFC5CDD6),
    coral = Color(0xFFE56B6F),
    divider = Color(0x18FFFFFF),
    onAccent = Color(0xFF071A12)
)

val AmoledGlass = ObsidianGlass.copy(
    isAmoled = true,
    canvas = Color(0xFF020304),
    glowPrimary = Color(0xFF081A14),
    glowSecondary = Color(0xFF0A0D12),
    surface1 = Color(0x0FFFFFFF),
    surface2 = Color(0x18FFFFFF)
)

val PorcelainGlass = GlassPalette(
    isDark = false,
    isAmoled = false,
    canvas = Color(0xFFF4F3EF),
    glowPrimary = Color(0xFFDFEDE6),
    glowSecondary = Color(0xFFEAE5D9),
    surface1 = Color(0xB8FFFFFF),       // 72% white frosted
    surface2 = Color(0xDEFFFFFF),       // 87% elevated white
    borderTopLeft = Color(0xE0FFFFFF),
    borderBottomRight = Color(0x1A14181C),
    ink = Color(0xFF121518),
    inkMuted = Color(0xFF565E66),
    inkSubtle = Color(0xFF818A94),
    emerald = Color(0xFF155E43),
    emeraldSoft = Color(0xFFDCECE4),
    gold = Color(0xFF9A7B4F),
    goldSoft = Color(0xFFF1E8D8),
    titanium = Color(0xFF49525C),
    coral = Color(0xFFC2494D),
    divider = Color(0x14121518),
    onAccent = Color(0xFFFFFFFF)
)

val LocalGlassPalette = staticCompositionLocalOf { ObsidianGlass }
val LocalGlassTier = staticCompositionLocalOf { GlassTier.MEDIUM }
