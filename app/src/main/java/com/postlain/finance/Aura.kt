package com.postlain.finance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postlain.finance.ui.theme.*

private val AuraLight = lightColorScheme(
    primary = PorcelainGlass.accent,
    onPrimary = PorcelainGlass.onAccent,
    primaryContainer = PorcelainGlass.accentSoft,
    onPrimaryContainer = PorcelainGlass.ink,
    secondary = PorcelainGlass.accent2,
    secondaryContainer = PorcelainGlass.goldSoft,
    background = PorcelainGlass.canvas,
    surface = PorcelainGlass.surface1,
    surfaceVariant = PorcelainGlass.surface2,
    onBackground = PorcelainGlass.ink,
    onSurface = PorcelainGlass.ink,
    onSurfaceVariant = PorcelainGlass.inkMuted,
    outlineVariant = PorcelainGlass.divider,
    error = PorcelainGlass.coral
)

private val AuraDark = darkColorScheme(
    primary = ObsidianGlass.accent,
    onPrimary = ObsidianGlass.onAccent,
    primaryContainer = ObsidianGlass.accentSoft,
    onPrimaryContainer = ObsidianGlass.ink,
    secondary = ObsidianGlass.accent2,
    secondaryContainer = ObsidianGlass.goldSoft,
    background = ObsidianGlass.canvas,
    surface = ObsidianGlass.surface1,
    surfaceVariant = ObsidianGlass.surface2,
    onBackground = ObsidianGlass.ink,
    onSurface = ObsidianGlass.ink,
    onSurfaceVariant = ObsidianGlass.inkMuted,
    outlineVariant = ObsidianGlass.divider,
    error = ObsidianGlass.coral
)

@Composable
fun AuraTheme(dark: Boolean, amoled: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val tier = remember(ctx) { detectGlassTier(ctx) }
    val palette = when {
        dark && amoled -> AmoledGlass
        dark -> ObsidianGlass
        else -> PorcelainGlass
    }
    val colors = if (amoled && dark) {
        AuraDark.copy(
            background = AmoledGlass.canvas,
            surface = AmoledGlass.surface1,
            surfaceVariant = AmoledGlass.surface2
        )
    } else if (dark) AuraDark else AuraLight

    CompositionLocalProvider(
        LocalGlassPalette provides palette,
        LocalGlassTier provides tier,
        LocalContentColor provides palette.ink
    ) {
        MaterialTheme(colorScheme = colors, typography = PostlainTypography, content = content)
    }
}

data class AuraDestination(val label: String, val icon: ImageVector, val tab: Int)

/**
 * Floating Personalized Google-Metallic Bottom Dock with centered gradient '+' FAB.
 */
@Composable
fun AuraBottomBar(items: List<AuraDestination>, selectedTab: Int, onSelect: (Int) -> Unit, onCreate: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val p = LocalGlassPalette.current
    val dockShape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = dockShape,
            color = p.surface1.copy(alpha = if (p.isDark) 0.94f else 0.96f),
            border = BorderStroke(1.dp, p.borderTopLeft.copy(alpha = 0.75f)),
            shadowElevation = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                items.forEachIndexed { i, item ->
                    if (i == 2) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            val scale by animateFloatAsState(if (selectedTab == 2) 1.05f else 1f, label = "fabScale")
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .scale(scale)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(p.metallicBrush)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(17.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCreate()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, "Ghi nhanh", tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                        }
                    } else {
                        val selected = selectedTab == item.tab
                        val tint by animateColorAsState(if (selected) p.accent else p.inkSubtle, label = "navTint")
                        val pillBg by animateColorAsState(if (selected) p.accentSoft else Color.Transparent, label = "navPill")
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(pillBg)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(item.tab)
                                }
                                .padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(item.icon, item.label, tint = tint, modifier = Modifier.size(21.dp))
                            Text(
                                item.label,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AuraEyebrow(text: String) = Text(
    text.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = LocalGlassPalette.current.accent
)

@Composable
fun AuraSection(title: String, action: String = "", onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = LocalGlassPalette.current.ink)
        if (action.isNotEmpty()) TextButton(onClick = onAction) { Text(action, color = LocalGlassPalette.current.accent, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun AuraEmpty(title: String, detail: String, action: String = "", onAction: () -> Unit = {}) {
    GlassCard(modifier = Modifier.fillMaxWidth(), radius = 20.dp) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = LocalGlassPalette.current.ink)
        Spacer(Modifier.height(4.dp))
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = LocalGlassPalette.current.inkMuted)
        if (action.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onAction, contentPadding = PaddingValues(0.dp)) {
                Text(action, color = LocalGlassPalette.current.accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AuraLoading() {
    MetallicTabLoader(title = "Đang mở POSTLAIN Life…")
}
