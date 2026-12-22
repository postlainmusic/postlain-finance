package com.postlain.finance

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postlain.finance.ui.theme.LocalGlassPalette
import kotlin.math.*

private data class OrbNode(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val angleDeg: Float,
    val isCreate: Boolean = false
)

private val orbNodes = listOf(
    OrbNode("today", "Hôm nay", Icons.Rounded.WbSunny, 162f),
    OrbNode("money", "Tài chính", Icons.Rounded.AccountBalanceWallet, 126f),
    OrbNode("create", "Tạo nhanh", Icons.Rounded.Add, 90f, isCreate = true),
    OrbNode("life", "Cuộc sống", Icons.Rounded.GridView, 54f),
    OrbNode("us", "Chúng ta", Icons.Rounded.People, 18f)
)

/**
 * Peak Liquid-Glass Radial Orb navigation.
 * - Resting state: 58dp frosted glass orb centered above the system gesture bar.
 * - Tap: toggles the 5-node radial arc fan smoothly.
 * - Hold & drag: fans out nodes, haptic ticks while hovering each node, release to navigate!
 * - Registers systemGestureExclusionRects so Android Home swipe never steals Orb gestures.
 */
@Composable
fun RadialGlassOrb(
    currentRoute: AppRoute,
    syncing: Boolean,
    alertCount: Int,
    onNavigate: (AppRoute) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val view = LocalView.current

    var expanded by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    val fanProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "orbFan"
    )
    val orbScale by animateFloatAsState(
        targetValue = if (expanded) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "orbScale"
    )
    val glowPulse by rememberInfiniteTransition(label = "orbGlow").animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbGlowAlpha"
    )

    val radiusPx = with(density) { 118.dp.toPx() }
    val nodeCenters = remember(radiusPx) {
        orbNodes.map { node ->
            val rad = Math.toRadians(node.angleDeg.toDouble())
            Offset((cos(rad) * radiusPx).toFloat(), (-sin(rad) * radiusPx).toFloat())
        }
    }

    fun activateNode(index: Int) {
        val node = orbNodes.getOrNull(index) ?: return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        expanded = false
        hoveredIndex = -1
        dragOffset = Offset.Zero
        when (node.id) {
            "today" -> onNavigate(AppRoute.Today)
            "money" -> onNavigate(AppRoute.Money(0))
            "create" -> onCreate()
            "life" -> onNavigate(AppRoute.LifeHub)
            "us" -> onNavigate(AppRoute.Us)
        }
    }

    fun isRouteActive(id: String): Boolean = when (id) {
        "today" -> currentRoute is AppRoute.Today
        "money" -> currentRoute is AppRoute.Money || currentRoute is AppRoute.Ledger || currentRoute is AppRoute.Allocation || currentRoute is AppRoute.Assets || currentRoute is AppRoute.Reports || currentRoute is AppRoute.Outlook || currentRoute is AppRoute.Calculator
        "life" -> currentRoute is AppRoute.LifeHub || currentRoute is AppRoute.LifeDomain
        "us" -> currentRoute is AppRoute.Us
        else -> false
    }

    // Subtle full-screen scrim when fan is open so user can tap outside to dismiss
    AnimatedVisibility(visible = expanded, enter = fadeIn(tween(160)), exit = fadeOut(tween(140))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (p.isDark) 0.42f else 0.18f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { expanded = false; hoveredIndex = -1 }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 5 Radial Arc Nodes
        if (fanProgress > 0.02f) {
            orbNodes.forEachIndexed { idx, node ->
                val center = nodeCenters[idx]
                val active = isRouteActive(node.id)
                val hovered = hoveredIndex == idx
                val scale by animateFloatAsState(
                    targetValue = (if (hovered) 1.22f else 1f) * fanProgress,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
                    label = "nodeScale$idx"
                )
                val accent = when {
                    node.isCreate -> p.emerald
                    node.id == "us" -> p.gold
                    active -> p.emerald
                    else -> p.ink
                }
                val bg = when {
                    node.isCreate -> p.emerald
                    hovered -> accent.copy(alpha = if (p.isDark) 0.28f else 0.18f)
                    active -> p.emeraldSoft
                    else -> p.surface2
                }
                val iconTint = if (node.isCreate) p.onAccent else if (hovered || active) accent else p.ink

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (center.x * fanProgress).roundToInt(),
                                (center.y * fanProgress).roundToInt() - with(density) { 18.dp.roundToPx() }
                            )
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = fanProgress.coerceIn(0f, 1f)
                        }
                ) {
                    Surface(
                        onClick = { activateNode(idx) },
                        shape = CircleShape,
                        color = bg,
                        border = BorderStroke(
                            if (hovered || active) 1.2.dp else 0.75.dp,
                            if (hovered || active) accent.copy(alpha = 0.85f) else p.borderTopLeft
                        ),
                        shadowElevation = if (hovered) 14.dp else 8.dp,
                        modifier = Modifier.size(if (node.isCreate) 56.dp else 50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(node.icon, node.label, tint = iconTint, modifier = Modifier.size(23.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        node.label,
                        color = if (p.isDark) Color.White else p.ink,
                        fontSize = 11.sp,
                        fontWeight = if (hovered || active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (p.isDark) Color(0xAA0B0D10) else Color(0xCCFFFFFF))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // The Floating 58dp Liquid Glass Orb
        val orbAccent = when {
            syncing -> p.emerald
            alertCount > 0 -> p.gold
            else -> p.emerald
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(66.dp)
                .onGloballyPositioned { coords ->
                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        val pos = coords.positionInRoot()
                        val rect = Rect(
                            pos.x.toInt(),
                            pos.y.toInt(),
                            (pos.x + coords.size.width).toInt(),
                            (pos.y + coords.size.height).toInt()
                        )
                        view.systemGestureExclusionRects = listOf(rect)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            expanded = true
                            dragOffset = Offset.Zero
                            hoveredIndex = -1
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            dragOffset += amount
                            val dist = dragOffset.getDistance()
                            if (dist < 28f) {
                                hoveredIndex = -1
                            } else {
                                var nearest = -1
                                var bestDist = Float.MAX_VALUE
                                nodeCenters.forEachIndexed { idx, center ->
                                    val d = (dragOffset - center).getDistance()
                                    if (d < bestDist) {
                                        bestDist = d
                                        nearest = idx
                                    }
                                }
                                if (nearest != hoveredIndex && bestDist < 140f) {
                                    hoveredIndex = nearest
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            if (hoveredIndex >= 0) activateNode(hoveredIndex)
                            else {
                                dragOffset = Offset.Zero
                                hoveredIndex = -1
                            }
                        },
                        onDragCancel = {
                            expanded = false
                            hoveredIndex = -1
                            dragOffset = Offset.Zero
                        }
                    )
                }
        ) {
            // Subtle ambient glow ring when syncing or alerts pending
            if (syncing || alertCount > 0 || expanded) {
                Box(
                    Modifier
                        .size(64.dp)
                        .graphicsLayer { alpha = if (syncing) glowPulse else 0.45f }
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(orbAccent.copy(alpha = 0.42f), Color.Transparent)))
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .graphicsLayer { scaleX = orbScale; scaleY = orbScale }
                    .shadow(16.dp, CircleShape, ambientColor = orbAccent.copy(alpha = 0.35f), spotColor = orbAccent.copy(alpha = 0.35f))
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                if (expanded) p.emerald else p.surface2,
                                if (expanded) p.emerald.copy(alpha = 0.85f) else p.canvas.copy(alpha = if (p.isDark) 0.86f else 0.90f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(p.borderTopLeft, orbAccent.copy(alpha = 0.45f), p.borderBottomRight)),
                        CircleShape
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        expanded = !expanded
                        if (!expanded) hoveredIndex = -1
                    }
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.Close else Icons.Rounded.Add,
                    contentDescription = if (expanded) "Đóng điều hướng" else "Mở điều hướng",
                    tint = if (expanded) p.onAccent else p.ink,
                    modifier = Modifier.size(26.dp)
                )
            }
            if (!expanded && alertCount > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-6).dp, y = 4.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(p.gold)
                        .border(1.5.dp, p.canvas, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (alertCount > 9) "9+" else alertCount.toString(),
                        color = p.onAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
