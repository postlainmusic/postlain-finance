package com.postlain.finance.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalContext
import kotlin.math.cos
import kotlin.math.sin

fun detectGlassTier(context: android.content.Context): GlassTier {
    val power = context.getSystemService(PowerManager::class.java)
    if (power?.isPowerSaveMode == true) return GlassTier.LOW
    return when {
        Build.VERSION.SDK_INT >= 33 -> GlassTier.HIGH
        Build.VERSION.SDK_INT >= 30 -> GlassTier.MEDIUM
        else -> GlassTier.LOW
    }
}

private const val CAUSTIC_AGSL = """
uniform float2 uRes;
uniform float uTime;
uniform float2 uTilt;
layout(color) uniform half4 uBase;
layout(color) uniform half4 uGlowA;
layout(color) uniform half4 uGlowB;
layout(color) uniform half4 uAccent;

half4 main(float2 coord) {
    float2 uv = coord / max(uRes, float2(1.0));
    float2 p = uv - 0.5;
    float t = uTime * 0.25;
    float w1 = sin(p.x * 4.2 + t + uTilt.x * 1.6) * cos(p.y * 3.6 - t * 0.8 + uTilt.y * 1.4);
    float w2 = cos(p.x * 2.8 - t * 0.7 - uTilt.y) * sin(p.y * 4.5 + t * 0.5 + uTilt.x);
    float caustic = clamp((w1 + w2) * 0.22 + 0.35, 0.0, 1.0);
    float2 c1 = float2(0.28 + 0.12 * sin(t) + uTilt.x * 0.08, 0.20 + 0.08 * cos(t * 0.9) + uTilt.y * 0.06);
    float2 c2 = float2(0.76 + 0.10 * cos(t * 0.8) - uTilt.x * 0.06, 0.68 + 0.10 * sin(t * 1.1) - uTilt.y * 0.05);
    float d1 = smoothstep(0.85, 0.0, length(uv - c1));
    float d2 = smoothstep(0.80, 0.0, length(uv - c2));
    half4 col = mix(uBase, uGlowA, d1 * 0.85);
    col = mix(col, uGlowB, d2 * 0.75);
    col = mix(col, uAccent, caustic * d1 * 0.16);
    return col;
}
"""

/**
 * Adaptive ambient caustic backdrop.
 * - API 33+ (HIGH): real-time AGSL RuntimeShader responding to subtle motion & tilt.
 * - API 26–32 (MEDIUM/LOW): smooth multi-layer radial gradient Canvas fallback at 60fps.
 */
@Composable
fun AmbientCausticBackdrop(
    modifier: Modifier = Modifier,
    tiltX: Float = 0f,
    tiltY: Float = 0f,
    accentBoost: Float = 1f,
    animate: Boolean = true
) {
    val palette = LocalGlassPalette.current
    val tier = LocalGlassTier.current
    val ctx = LocalContext.current
    val effectiveTier = remember(tier, ctx) { if (tier == GlassTier.HIGH && Build.VERSION.SDK_INT < 33) GlassTier.MEDIUM else tier }

    val time by if (animate && effectiveTier != GlassTier.LOW) {
        val transition = rememberInfiniteTransition(label = "caustic")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 62.8318f,
            animationSpec = infiniteRepeatable(tween(42000, easing = LinearEasing), RepeatMode.Restart),
            label = "causticTime"
        )
    } else remember { mutableFloatStateOf(0f) }

    if (effectiveTier == GlassTier.HIGH && Build.VERSION.SDK_INT >= 33) {
        val shader = remember { runCatching { RuntimeShader(CAUSTIC_AGSL) }.getOrNull() }
        if (shader != null) {
            Canvas(modifier.fillMaxSize()) {
                shader.setFloatUniform("uRes", size.width, size.height)
                shader.setFloatUniform("uTime", time)
                shader.setFloatUniform("uTilt", tiltX.coerceIn(-1f, 1f), tiltY.coerceIn(-1f, 1f))
                shader.setColorUniform("uBase", android.graphics.Color.argb(255, (palette.canvas.red * 255).toInt(), (palette.canvas.green * 255).toInt(), (palette.canvas.blue * 255).toInt()))
                shader.setColorUniform("uGlowA", android.graphics.Color.argb(255, (palette.glowPrimary.red * 255).toInt(), (palette.glowPrimary.green * 255).toInt(), (palette.glowPrimary.blue * 255).toInt()))
                shader.setColorUniform("uGlowB", android.graphics.Color.argb(255, (palette.glowSecondary.red * 255).toInt(), (palette.glowSecondary.green * 255).toInt(), (palette.glowSecondary.blue * 255).toInt()))
                val acc = palette.emerald.copy(alpha = (if (palette.isDark) 0.55f else 0.25f) * accentBoost)
                shader.setColorUniform("uAccent", android.graphics.Color.argb((acc.alpha * 255).toInt(), (acc.red * 255).toInt(), (acc.green * 255).toInt(), (acc.blue * 255).toInt()))
                drawRect(ShaderBrush(shader))
            }
            return
        }
    }

    // Graceful Canvas fallback (API 26–32 or Battery Saver)
    Canvas(modifier.fillMaxSize()) {
        drawRect(palette.canvas)
        val dx = sin(time * 0.25f) * 0.08f + tiltX * 0.06f
        val dy = cos(time * 0.2f) * 0.06f + tiltY * 0.05f
        drawRect(
            Brush.radialGradient(
                colors = listOf(palette.glowPrimary.copy(alpha = 0.9f), Color.Transparent),
                center = Offset(size.width * (0.28f + dx), size.height * (0.18f + dy)),
                radius = size.maxDimension * 0.72f
            )
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(palette.glowSecondary.copy(alpha = 0.85f), Color.Transparent),
                center = Offset(size.width * (0.78f - dx), size.height * (0.70f - dy)),
                radius = size.maxDimension * 0.75f
            )
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(palette.emerald.copy(alpha = (if (palette.isDark) 0.09f else 0.06f) * accentBoost), Color.Transparent),
                center = Offset(size.width * (0.50f + dx * 0.5f), size.height * (0.12f - dy * 0.4f)),
                radius = size.maxDimension * 0.48f
            )
        )
    }
}
