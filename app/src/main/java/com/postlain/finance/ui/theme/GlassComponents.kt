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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    radius: Dp = 24.dp,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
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

    Column(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .border(BorderStroke(0.75.dp, borderBrush), shape)
            .then(clickMod)
            .padding(contentPadding),
        content = content
    )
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
            .border(0.75.dp, p.borderTopLeft.copy(alpha = 0.5f), outerShape)
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val bg by animateColorAsState(if (selected) p.emeraldSoft else Color.Transparent, tween(180), label = "segBg")
            val fg by animateColorAsState(if (selected) p.emerald else p.inkMuted, tween(180), label = "segFg")
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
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
    accent: Color = LocalGlassPalette.current.emerald
) {
    val p = LocalGlassPalette.current
    val bg by animateColorAsState(if (selected) accent.copy(alpha = if (p.isDark) 0.20f else 0.14f) else p.surface1, tween(160), label = "pillBg")
    val fg by animateColorAsState(if (selected) accent else p.inkMuted, tween(160), label = "pillFg")
    val borderColor by animateColorAsState(if (selected) accent.copy(alpha = 0.55f) else p.borderTopLeft.copy(alpha = 0.45f), tween(160), label = "pillBd")
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(0.75.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun GlassBadge(text: String, color: Color = LocalGlassPalette.current.emerald, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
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
    lineColor: Color = LocalGlassPalette.current.emerald,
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
