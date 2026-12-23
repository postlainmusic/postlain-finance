package com.postlain.finance.ui.theme

import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

fun detectGlassTier(context: android.content.Context): GlassTier {
    val power = context.getSystemService(PowerManager::class.java)
    if (power?.isPowerSaveMode == true) return GlassTier.LOW
    return when {
        Build.VERSION.SDK_INT >= 33 -> GlassTier.HIGH
        Build.VERSION.SDK_INT >= 30 -> GlassTier.MEDIUM
        else -> GlassTier.LOW
    }
}

/**
 * Quiet, solid architectural canvas. Eliminates distracting animated glows and AGSL shader noise
 * so typography, financial figures, and hierarchy remain unmistakably crisp.
 */
@Composable
fun AmbientCausticBackdrop(
    modifier: Modifier = Modifier,
    tiltX: Float = 0f,
    tiltY: Float = 0f,
    accentBoost: Float = 1f,
    animate: Boolean = false
) {
    val palette = LocalGlassPalette.current
    Box(modifier.fillMaxSize().background(palette.canvas))
}
