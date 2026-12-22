package com.postlain.finance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.postlain.finance.ui.theme.*

private val AuraLight = lightColorScheme(
    primary = PorcelainGlass.emerald,
    onPrimary = PorcelainGlass.onAccent,
    primaryContainer = PorcelainGlass.emeraldSoft,
    onPrimaryContainer = PorcelainGlass.ink,
    secondary = PorcelainGlass.gold,
    secondaryContainer = PorcelainGlass.goldSoft,
    background = PorcelainGlass.canvas,
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAE8E2),
    onBackground = PorcelainGlass.ink,
    onSurface = PorcelainGlass.ink,
    onSurfaceVariant = PorcelainGlass.inkMuted,
    outlineVariant = PorcelainGlass.divider,
    error = PorcelainGlass.coral
)

private val AuraDark = darkColorScheme(
    primary = ObsidianGlass.emerald,
    onPrimary = ObsidianGlass.onAccent,
    primaryContainer = ObsidianGlass.emeraldSoft,
    onPrimaryContainer = ObsidianGlass.ink,
    secondary = ObsidianGlass.gold,
    secondaryContainer = ObsidianGlass.goldSoft,
    background = ObsidianGlass.canvas,
    surface = Color(0xFF13171C),
    surfaceVariant = Color(0xFF1C2229),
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
            surface = Color(0xFF0A0D10),
            surfaceVariant = Color(0xFF14191F)
        )
    } else if (dark) AuraDark else AuraLight

    CompositionLocalProvider(
        LocalGlassPalette provides palette,
        LocalGlassTier provides tier
    ) {
        MaterialTheme(colorScheme = colors, typography = PostlainTypography, content = content)
    }
}

data class AuraDestination(val label: String, val icon: ImageVector, val tab: Int)

@Composable
fun AuraBottomBar(items: List<AuraDestination>, selectedTab: Int, onSelect: (Int) -> Unit, onCreate: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalGlassPalette.current
    Surface(tonalElevation = 0.dp, shadowElevation = 10.dp, color = palette.surface1) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, item ->
                if (i == 2) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val scale by animateFloatAsState(if (selectedTab == 2) 1.04f else 1f, label = "createScale")
                        Surface(
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onCreate() },
                            shape = CircleShape,
                            color = palette.emerald,
                            contentColor = palette.onAccent,
                            modifier = Modifier.size(48.dp).scale(scale)
                        ) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, "Tạo", Modifier.size(23.dp)) }
                        }
                    }
                } else {
                    val selected = selectedTab == item.tab
                    val tint by animateColorAsState(if (selected) palette.ink else palette.inkMuted, label = "navTint")
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(item.tab)
                        }.padding(top = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(item.icon, item.label, tint = tint, modifier = Modifier.size(22.dp))
                        Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                        Box(Modifier.width(if (selected) 16.dp else 0.dp).height(2.dp).background(palette.emerald, RoundedCornerShape(1.dp)))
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
    color = LocalGlassPalette.current.inkMuted
)

@Composable
fun AuraSection(title: String, action: String = "", onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = LocalGlassPalette.current.ink)
        if (action.isNotEmpty()) TextButton(onClick = onAction) { Text(action, color = LocalGlassPalette.current.emerald) }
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
                Text(action, color = LocalGlassPalette.current.emerald)
            }
        }
    }
}

@Composable
fun AuraLoading() {
    Box(Modifier.fillMaxSize()) {
        AmbientCausticBackdrop()
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 72.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AuraEyebrow("POSTLAIN LIFE")
            Text("Đang mở không gian của hai bạn…", style = MaterialTheme.typography.headlineLarge, color = LocalGlassPalette.current.ink)
            repeat(3) { i ->
                GlassCard(Modifier.fillMaxWidth().height(if (i == 0) 132.dp else 72.dp), radius = 22.dp) {}
            }
        }
    }
}
