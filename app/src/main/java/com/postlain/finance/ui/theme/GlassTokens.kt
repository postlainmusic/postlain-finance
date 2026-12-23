package com.postlain.finance.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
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
        get() = Brush.linearGradient(listOf(Color(0xFF4F8CFF), Color(0xFF6E59F7), Color(0xFFA855F7)))

    val heroCardBrush: Brush
        get() = Brush.linearGradient(listOf(heroStart, heroMid, heroEnd))
}

/**
 * Default Flagship Theme: Google-style Dark Metallic Blue-Purple-Black (#090B12).
 */
val ObsidianGlass = GlassPalette(
    isDark = true,
    isAmoled = false,
    canvas = Color(0xFF090B12),
    glowPrimary = Color(0xFF152046),
    glowSecondary = Color(0xFF221640),
    surface1 = Color(0xFF121624),
    surface2 = Color(0xFF191F33),
    surface3 = Color(0xFF232B45),
    borderTopLeft = Color(0x3D8AA4FF),
    borderBottomRight = Color(0x14A855F7),
    ink = Color(0xFFF2F5FF),
    inkMuted = Color(0xFF9EA8C7),
    inkSubtle = Color(0xFF667294),
    accent = Color(0xFF6E8BFF),
    accent2 = Color(0xFFA78BFA),
    accentSoft = Color(0x296E8BFF),
    emerald = Color(0xFF34D399),
    emeraldSoft = Color(0x2634D399),
    gold = Color(0xFFFBBF24),
    goldSoft = Color(0x26FBBF24),
    titanium = Color(0xFFC5CEE8),
    coral = Color(0xFFFB7185),
    coralSoft = Color(0x26FB7185),
    cyan = Color(0xFF38BDF8),
    cyanSoft = Color(0x2638BDF8),
    divider = Color(0x248AA4FF),
    onAccent = Color(0xFFFFFFFF),
    heroStart = Color(0xFF1B2A52),
    heroMid = Color(0xFF2B1F56),
    heroEnd = Color(0xFF131B33)
)

/**
 * AMOLED Pure Black Metallic (#000000).
 */
val AmoledGlass = ObsidianGlass.copy(
    isAmoled = true,
    canvas = Color(0xFF000000),
    glowPrimary = Color(0xFF101936),
    glowSecondary = Color(0xFF1B1133),
    surface1 = Color(0xFF0C0F1A),
    surface2 = Color(0xFF14192B),
    surface3 = Color(0xFF1E2640)
)

/**
 * Light Metallic Silver-Sapphire (#F2F4FA).
 */
val PorcelainGlass = GlassPalette(
    isDark = false,
    isAmoled = false,
    canvas = Color(0xFFF2F4FA),
    glowPrimary = Color(0xFFE0E7FF),
    glowSecondary = Color(0xFFF3E8FF),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF4F6FC),
    surface3 = Color(0xFFE6EAF6),
    borderTopLeft = Color(0x384F6CF5),
    borderBottomRight = Color(0x1E8B5CF6),
    ink = Color(0xFF121829),
    inkMuted = Color(0xFF55607A),
    inkSubtle = Color(0xFF8792AC),
    accent = Color(0xFF4F6CF5),
    accent2 = Color(0xFF8B5CF6),
    accentSoft = Color(0xFFECEFFF),
    emerald = Color(0xFF059669),
    emeraldSoft = Color(0xFFE6F8F1),
    gold = Color(0xFFD97706),
    goldSoft = Color(0xFFFEF4E4),
    titanium = Color(0xFF4A5572),
    coral = Color(0xFFE11D48),
    coralSoft = Color(0xFFFDECEF),
    cyan = Color(0xFF0284C7),
    cyanSoft = Color(0xFFE8F5FE),
    divider = Color(0x1F4F6CF5),
    onAccent = Color(0xFFFFFFFF),
    heroStart = Color(0xFF2845A8),
    heroMid = Color(0xFF5B35B5),
    heroEnd = Color(0xFF1F2D6B)
)

val LocalGlassPalette = staticCompositionLocalOf { ObsidianGlass }
val LocalGlassTier = staticCompositionLocalOf { GlassTier.MEDIUM }
