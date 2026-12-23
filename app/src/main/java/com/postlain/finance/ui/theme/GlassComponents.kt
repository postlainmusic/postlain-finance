package com.postlain.finance.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

private val vnFormat: NumberFormat by lazy { NumberFormat.getIntegerInstance(Locale("vi", "VN")) }
fun formatMoneyTnum(value: Long): String = vnFormat.format(value) + " ₫"

@Composable
fun GlassCard(
    modifier: Modifier = Modifier.fillMaxWidth(),
    elevated: Boolean = false,
    radius: Dp = 22.dp,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(radius)
    val baseFill = if (elevated) p.surface2 else p.surface1
    val borderBrush = Brush.linearGradient(
        colors = listOf(accentGlow?.copy(alpha = 0.45f) ?: p.borderTopLeft, p.borderBottomRight),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
    val bgModifier = if (accentGlow != null) {
        Modifier.background(
            Brush.linearGradient(
                listOf(accentGlow.copy(alpha = if (p.isDark) 0.16f else 0.10f), baseFill)
            ),
            shape
        )
    } else {
        Modifier.background(baseFill, shape)
    }

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    CompositionLocalProvider(LocalContentColor provides p.ink) {
        Column(
            modifier = modifier
                .clip(shape)
                .then(bgModifier)
                .border(BorderStroke(0.85.dp, borderBrush), shape)
                .then(clickMod)
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun MetallicHeroCard(
    modifier: Modifier = Modifier.fillMaxWidth(),
    radius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(radius)
    val borderBrush = Brush.linearGradient(
        listOf(Color(0x6693B2FF), Color(0x38C084FC), Color(0x2238BDF8))
    )
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    CompositionLocalProvider(LocalContentColor provides Color(0xFFF4F7FF)) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(p.heroCardBrush, shape)
                .border(BorderStroke(1.dp, borderBrush), shape)
                .then(clickMod)
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun MetallicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = if (enabled) p.metallicBrush else Brush.linearGradient(listOf(p.surface3, p.surface3)),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else p.inkSubtle,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun DuotoneIcon(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    radius: Dp = 12.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(tint.copy(alpha = 0.17f))
            .border(0.6.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Branded metallic-pastel micro-loading screen for smooth tab transitions.
 */
@Composable
fun MetallicTabLoader(title: String, modifier: Modifier = Modifier) {
    val p = LocalGlassPalette.current
    val progress = remember { Animatable(0.15f) }
    LaunchedEffect(title) {
        progress.snapTo(0.15f)
        progress.animateTo(1f, tween(210, easing = FastOutSlowInEasing))
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentAlignment = Alignment.Center
    ) {
        // Subtle metallic wave at bottom
        Canvas(Modifier.fillMaxWidth().height(150.dp).align(Alignment.BottomCenter)) {
            val w = size.width
            val h = size.height
            val wave1 = Path().apply {
                moveTo(0f, h * 0.35f)
                cubicTo(w * 0.3f, h * 0.08f, w * 0.7f, h * 0.65f, w, h * 0.28f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(wave1, color = p.accent.copy(alpha = 0.13f))
            val wave2 = Path().apply {
                moveTo(0f, h * 0.56f)
                cubicTo(w * 0.35f, h * 0.28f, w * 0.65f, h * 0.80f, w, h * 0.45f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(wave2, color = p.accent2.copy(alpha = 0.12f))
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.offset(y = (-24).dp)
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.metallicBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("PL", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
            }
            Text(title, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(p.surface3)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value)
                        .clip(CircleShape)
                        .background(p.metallicBrush)
                )
            }
        }
    }
}

@Composable
fun GlassSegmentedBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGlassPalette.current
    val outerShape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(p.surface1)
            .border(0.8.dp, p.borderTopLeft.copy(alpha = 0.6f), outerShape)
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val fg by animateColorAsState(if (selected) Color.White else p.inkMuted, tween(160), label = "segFg")
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (selected) Modifier.background(p.metallicBrush)
                        else Modifier.background(Color.Transparent)
                    )
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = fg,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun GlassPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = LocalGlassPalette.current.accent
) {
    val p = LocalGlassPalette.current
    val bg by animateColorAsState(if (selected) accent.copy(alpha = if (p.isDark) 0.22f else 0.14f) else p.surface1, tween(150), label = "pillBg")
    val fg by animateColorAsState(if (selected) accent else p.inkMuted, tween(150), label = "pillFg")
    val borderColor by animateColorAsState(if (selected) accent.copy(alpha = 0.6f) else p.borderTopLeft.copy(alpha = 0.5f), tween(150), label = "pillBd")
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(0.8.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun GlassBadge(text: String, color: Color = LocalGlassPalette.current.accent, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.6.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun AnimatedMoneyText(
    value: Long,
    hidden: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayLarge,
    color: Color = LocalGlassPalette.current.ink
) {
    if (hidden) {
        Text("•••••• ₫", modifier = modifier, style = style.copy(fontFeatureSettings = "tnum"), color = color)
        return
    }
    val safeTarget = value.coerceIn(-2_000_000_000L, 2_000_000_000L).toInt()
    val useDirect = value != safeTarget.toLong()
    val animated by animateIntAsState(
        targetValue = safeTarget,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "moneyRoll"
    )
    Text(
        text = formatMoneyTnum(if (useDirect) value else animated.toLong()),
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = 1
    )
}

@Composable
fun MiniSparkline(
    points: List<Long>,
    modifier: Modifier = Modifier,
    lineColor: Color = LocalGlassPalette.current.accent,
    strokeWidth: Dp = 2.dp
) {
    if (points.size < 2) {
        Spacer(modifier)
        return
    }
    val maxVal = (points.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
    val minVal = (points.minOrNull() ?: 0L).toFloat()
    val range = (maxVal - minVal).coerceAtLeast(1f)
    Canvas(modifier) {
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        val path = Path()
        val fill = Path()
        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val normalized = (v - minVal) / range
            val y = size.height - (normalized * size.height * 0.82f + size.height * 0.09f)
            if (idx == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(size.width, size.height)
        fill.close()
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.24f), Color.Transparent))
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val lastY = size.height - (((points.last() - minVal) / range) * size.height * 0.82f + size.height * 0.09f)
        drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = Offset(size.width, lastY))
    }
}
