package com.postlain.finance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    secondary = PorcelainGlass.titanium,
    secondaryContainer = PorcelainGlass.surface2,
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
    secondary = ObsidianGlass.titanium,
    secondaryContainer = ObsidianGlass.surface2,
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
 * Quiet, architectural flat bottom navigation bar with a single hairline top divider.
 * No floating dock shadows, no selected pill background, no gradient FAB.
 */
@Composable
fun AuraBottomBar(items: List<AuraDestination>, selectedTab: Int, onSelect: (Int) -> Unit, onCreate: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val p = LocalGlassPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.canvas)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = p.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, item ->
                if (i == 2) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(p.ink)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onCreate()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, "Ghi nhanh", tint = p.canvas, modifier = Modifier.size(22.dp))
                        }
                    }
                } else {
                    val selected = selectedTab == item.tab
                    val tint by animateColorAsState(if (selected) p.ink else p.inkSubtle, tween(140), label = "navTint")
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(interactionSource = interaction, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.tab)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(item.icon, item.label, tint = tint, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.height(3.dp))
                        Text(
                            item.label,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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

@Composable
fun AuraEyebrow(text: String) = Text(
    text.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = LocalGlassPalette.current.inkSubtle,
    letterSpacing = 0.8.sp
)

@Composable
fun AuraSection(title: String, action: String = "", onAction: () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = LocalGlassPalette.current.ink)
        if (action.isNotEmpty()) {
            Text(
                action,
                color = LocalGlassPalette.current.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onAction).padding(vertical = 4.dp, horizontal = 2.dp)
            )
        }
    }
}

@Composable
fun AuraEmpty(title: String, detail: String, action: String = "", onAction: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = LocalGlassPalette.current.ink)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = LocalGlassPalette.current.inkMuted)
        if (action.isNotEmpty()) {
            Text(
                action,
                color = LocalGlassPalette.current.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onAction).padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun AuraLoading() {
    MetallicTabLoader(title = "Đang tải…")
}
