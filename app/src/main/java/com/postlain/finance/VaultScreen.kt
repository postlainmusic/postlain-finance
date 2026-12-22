package com.postlain.finance

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postlain.finance.ui.theme.*

@Composable
private fun rememberDeviceTilt(): Pair<Float, Float> {
    val ctx = LocalContext.current
    var tilt by remember { mutableStateOf(0f to 0f) }
    DisposableEffect(ctx) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) return@DisposableEffect onDispose {}
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val tx = if (sensor.type == Sensor.TYPE_ROTATION_VECTOR) (event.values[1] * 2.2f) else (-event.values[0] / 6f)
                val ty = if (sensor.type == Sensor.TYPE_ROTATION_VECTOR) (event.values[0] * 2.2f) else (event.values[1] / 6f)
                tilt = (tilt.first * 0.85f + tx.coerceIn(-1f, 1f) * 0.15f) to
                    (tilt.second * 0.85f + ty.coerceIn(-1f, 1f) * 0.15f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return tilt
}

@Composable
fun SplashVault() {
    val p = LocalGlassPalette.current
    val pulse by rememberInfiniteTransition(label = "splashPulse").animateFloat(
        0.96f, 1.04f,
        infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AmbientCausticBackdrop(accentBoost = 1.4f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }
        ) {
            Box(
                Modifier.size(72.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(p.emerald.copy(alpha = 0.25f), p.gold.copy(alpha = 0.18f))))
                    .border(1.dp, p.borderTopLeft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("P", fontFamily = EditorialSerif, fontSize = 36.sp, fontWeight = FontWeight.Medium, color = p.ink)
            }
            Text("POSTLAIN LIFE", style = MaterialTheme.typography.labelSmall, letterSpacing = 3.sp, color = p.inkMuted)
        }
    }
}

@Composable
fun VaultLockScreen(
    loginName: String,
    busy: Boolean,
    errorMessage: String,
    onUnlock: () -> Unit
) {
    val p = LocalGlassPalette.current
    val (tx, ty) = rememberDeviceTilt()
    val haptic = LocalHapticFeedback.current
    Box(Modifier.fillMaxSize()) {
        AmbientCausticBackdrop(tiltX = tx, tiltY = ty, accentBoost = 1.15f)
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.height(12.dp))
                Text("POSTLAIN LIFE", style = MaterialTheme.typography.labelSmall, letterSpacing = 2.6.sp, color = p.inkMuted)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier.size(88.dp)
                        .graphicsLayer {
                            translationX = tx * 8f
                            translationY = ty * 6f
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (loginName == "wife") listOf(p.gold.copy(alpha = 0.30f), p.surface2)
                                else listOf(p.emerald.copy(alpha = 0.30f), p.surface2)
                            )
                        )
                        .border(1.dp, p.borderTopLeft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (loginName == "wife") Icons.Rounded.Favorite else Icons.Rounded.Shield,
                        null,
                        tint = if (loginName == "wife") p.gold else p.emerald,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    "Chào lại, ${role(loginName)}.",
                    fontFamily = EditorialSerif,
                    fontSize = 36.sp,
                    lineHeight = 42.sp,
                    color = p.ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    "Dùng vân tay, khuôn mặt hoặc mã khóa máy để mở không gian gia đình.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                if (errorMessage.isNotEmpty()) {
                    Text(
                        errorMessage,
                        color = p.coral,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onUnlock()
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.emerald, contentColor = p.onAccent),
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Icon(Icons.Rounded.Fingerprint, null, Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Mở khóa", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "Hai người · Một nhịp sống",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.inkSubtle,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
fun LivingVaultLogin(
    existing: String,
    busy: Boolean,
    errorMessage: String,
    onLogin: (String, String) -> Unit
) {
    val p = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current
    val (tx, ty) = rememberDeviceTilt()
    var selected by remember { mutableStateOf(if (existing == "wife") "wife" else if (existing == "husband") "husband" else "") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        AmbientCausticBackdrop(tiltX = tx, tiltY = ty, accentBoost = 1.25f)
        Column(
            Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("POSTLAIN LIFE", style = MaterialTheme.typography.labelSmall, letterSpacing = 2.6.sp, color = p.inkMuted)
                Text(
                    "Hai người.\nMột nhịp sống.",
                    fontFamily = EditorialSerif,
                    fontSize = 44.sp,
                    lineHeight = 48.sp,
                    color = p.ink
                )
                Text(
                    "Tài chính, lịch trình, sức khỏe và kế hoạch chung trong một không gian riêng tư.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = p.inkMuted
                )
            }

            // Two Living Glass Partner Cards reacting to device tilt
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("husband" to "Chồng", "wife" to "Vợ").forEach { (id, label) ->
                    val isSelected = selected == id
                    val accent = if (id == "wife") p.gold else p.emerald
                    val cardScale by animateFloatAsState(if (isSelected) 1.02f else 0.98f, spring(0.75f, 380f), label = "cardScale")
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                scaleX = cardScale
                                scaleY = cardScale
                                translationX = tx * (if (id == "husband") -5f else 5f)
                                translationY = ty * 4f
                            },
                        elevated = isSelected,
                        radius = 24.dp,
                        accentGlow = if (isSelected) accent else null,
                        onClick = {
                            if (existing.isEmpty() || existing == id) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selected = id
                            }
                        },
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f))
                                .border(0.75.dp, accent.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label.take(1), fontFamily = EditorialSerif, fontSize = 22.sp, color = accent)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(label, style = MaterialTheme.typography.titleLarge, color = p.ink)
                        Text(
                            if (isSelected) "Đang chọn" else "Chạm để mở",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) accent else p.inkMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = selected.isNotEmpty(),
                enter = fadeIn(tween(220)) + expandVertically(spring(0.8f, 320f)),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                GlassCard(elevated = true, radius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Đăng nhập · ${role(selected)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = p.ink,
                            modifier = Modifier.weight(1f)
                        )
                        if (existing.isEmpty()) {
                            TextButton(onClick = { selected = if (selected == "husband") "wife" else "husband"; password = "" }) {
                                Text("Đổi", color = p.emerald)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Mật khẩu") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    if (showPassword) "Ẩn mật khẩu" else "Hiện mật khẩu",
                                    tint = p.inkMuted
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (!busy && password.isNotEmpty()) onLogin(selected, password)
                        }),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (selected == "wife") p.gold else p.emerald,
                            unfocusedBorderColor = p.divider,
                            focusedTextColor = p.ink,
                            unfocusedTextColor = p.ink,
                            focusedContainerColor = p.canvas.copy(alpha = 0.35f),
                            unfocusedContainerColor = p.canvas.copy(alpha = 0.2f)
                        )
                    )
                    if (errorMessage.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(errorMessage, color = p.coral, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        enabled = !busy && password.isNotEmpty(),
                        onClick = { onLogin(selected, password) },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected == "wife") p.gold else p.emerald,
                            contentColor = p.onAccent
                        ),
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = p.onAccent)
                            Spacer(Modifier.width(10.dp))
                            Text("Đang mở khóa…")
                        } else {
                            Text("Đăng nhập", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "Dữ liệu riêng của mỗi người luôn tách biệt tuyệt đối.",
                style = MaterialTheme.typography.bodyMedium,
                color = p.inkSubtle,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
