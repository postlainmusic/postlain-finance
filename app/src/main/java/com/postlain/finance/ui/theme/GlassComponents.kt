package com.postlain.finance.ui.theme

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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

/**
 * Restrained tonal surface container. Use sparingly for grouped rows or primary controls,
 * not around every single section.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier.fillMaxWidth(),
    elevated: Boolean = false,
    radius: Dp = 16.dp,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(radius)
    val fill = if (elevated) p.surface2 else p.surface1
    val borderColor = accentGlow?.copy(alpha = 0.35f) ?: p.divider
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    CompositionLocalProvider(LocalContentColor provides p.ink) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(fill, shape)
                .border(BorderStroke(0.5.dp, borderColor), shape)
                .then(clickMod)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Quiet flat editorial hero container — typography and numbers lead, no metallic gradient.
 */
@Composable
fun MetallicHeroCard(
    modifier: Modifier = Modifier.fillMaxWidth(),
    radius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(vertical = 8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    CompositionLocalProvider(LocalContentColor provides p.ink) {
        Column(
            modifier = modifier
                .then(clickMod)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Clean solid primary action button (no gradient, no glow).
 */
@Composable
fun MetallicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (enabled) p.accent else p.surface3, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) p.onAccent else p.inkSubtle,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * Clean bare icon without pastel background box or border.
 */
@Composable
fun DuotoneIcon(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    iconSize: Dp = 20.dp,
    radius: Dp = 0.dp
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Minimal, quiet loading state (no decorative waves, logos, or animated bars).
 */
@Composable
fun MetallicTabLoader(title: String, modifier: Modifier = Modifier) {
    val p = LocalGlassPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = p.accent,
                trackColor = p.divider,
                strokeWidth = 2.dp,
                modifier = Modifier.size(26.dp)
            )
            Text(title, color = p.inkMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val fg by animateColorAsState(if (selected) p.ink else p.inkMuted, tween(140), label = "segFg")
            Column(
                modifier = Modifier
                    .clickable { onSelect(i) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    label,
                    color = fg,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
                Box(
                    Modifier
                        .width(if (selected) 24.dp else 0.dp)
                        .height(2.dp)
                        .background(p.accent, CircleShape)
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
    val bg by animateColorAsState(if (selected) accent.copy(alpha = 0.14f) else p.surface1, tween(140), label = "pillBg")
    val fg by animateColorAsState(if (selected) accent else p.inkMuted, tween(140), label = "pillFg")
    val borderColor by animateColorAsState(if (selected) accent.copy(alpha = 0.45f) else p.divider, tween(140), label = "pillBd")
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(0.6.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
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
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 320f),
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
    strokeWidth: Dp = 1.75.dp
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
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.14f), Color.Transparent))
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val lastY = size.height - (((points.last() - minVal) / range) * size.height * 0.82f + size.height * 0.09f)
        drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(size.width, lastY))
    }
}
