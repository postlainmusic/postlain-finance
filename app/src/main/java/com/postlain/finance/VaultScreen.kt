package com.postlain.finance

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
    MetallicTabLoader(title = "POSTLAIN Life")
}

@Composable
fun VaultLockScreen(
    loginName: String,
    busy: Boolean,
    errorMessage: String,
    onUnlock: () -> Unit,
    onPasswordUnlock: (String) -> Unit
) {
    val p = LocalGlassPalette.current
    val ctx = LocalContext.current
    val (tx, ty) = rememberDeviceTilt()
    val haptic = LocalHapticFeedback.current
    var usePassword by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val displayName = remember(loginName) {
        if (loginName == "wife") AppPrefs.partnerB(ctx) else AppPrefs.partnerA(ctx)
    }

    Box(Modifier.fillMaxSize()) {
        AmbientCausticBackdrop(tiltX = tx, tiltY = ty, accentBoost = 1.15f)
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("POSTLAIN Life", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.accent)
                GlassBadge("v${BuildConfig.VERSION_NAME}", color = p.accent)
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier
                        .size(64.dp)
                        .graphicsLayer {
                            translationX = tx * 6f
                            translationY = ty * 5f
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(p.metallicBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Face,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Xin chào $displayName",
                        style = MaterialTheme.typography.displayLarge,
                        color = p.ink
                    )
                    Text(
                        "Mở khóa bằng Khuôn mặt, Vân tay hoặc mật khẩu tài khoản gia đình.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.inkMuted
                    )
                }

                if (usePassword) {
                    GlassCard(radius = 22.dp, elevated = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextField(
                                value = password,
                                onValueChange = { password = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Mật khẩu tài khoản") },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    if (password.isNotEmpty() && !busy) onPasswordUnlock(password)
                                }),
                                trailingIcon = {
                                    TextButton(onClick = { showPassword = !showPassword }) {
                                        Text(if (showPassword) "Ẩn" else "Hiện", color = p.accent, fontWeight = FontWeight.Bold)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = TextFieldDefaults.colors(
                                    unfocusedContainerColor = p.surface1,
                                    focusedContainerColor = p.surface1,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedIndicatorColor = p.accent,
                                    unfocusedTextColor = p.ink,
                                    focusedTextColor = p.ink
                                )
                            )
                            MetallicButton(
                                text = if (busy) "Đang xác thực…" else "Mở khóa bằng mật khẩu",
                                enabled = !busy && password.isNotEmpty(),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPasswordUnlock(password)
                                }
                            )
                            TextButton(
                                onClick = { usePassword = false },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Quay lại Khuôn mặt / Vân tay", color = p.inkMuted, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    GlassCard(radius = 20.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            DuotoneIcon(Icons.Rounded.Fingerprint, p.accent, size = 46.dp, iconSize = 24.dp, radius = 14.dp)
                            Column(Modifier.weight(1f)) {
                                Text("Sẵn sàng quét sinh trắc học", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink)
                                Text("Hỗ trợ cả Khuôn mặt & Cảm biến vân tay", fontSize = 12.sp, color = p.inkMuted)
                            }
                        }
                    }
                }

                if (errorMessage.isNotEmpty()) {
                    Text(errorMessage, color = p.coral, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!usePassword) {
                    MetallicButton(
                        text = "Mở bằng Khuôn mặt / Vân tay",
                        enabled = !busy,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onUnlock()
                        }
                    )
                    OutlinedButton(
                        onClick = { usePassword = true },
                        enabled = !busy,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, p.borderTopLeft),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("Nhập mật khẩu tài khoản", color = p.ink, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    "Mã hóa AES-GCM · Không gian riêng tư hai vợ chồng",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.inkSubtle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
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
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val (tx, ty) = rememberDeviceTilt()
    var selected by remember { mutableStateOf(if (existing == "wife") "wife" else if (existing == "husband") "husband" else "husband") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        AmbientCausticBackdrop(tiltX = tx, tiltY = ty, accentBoost = 1.25f)
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("POSTLAIN Life", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.accent)
                GlassBadge("v${BuildConfig.VERSION_NAME}", color = p.accent)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Hai người.\nMột nhịp sống.",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp, lineHeight = 42.sp),
                    color = p.ink
                )
                Text(
                    "Tài chính, lịch trình, sức khỏe và kế hoạch chung trong một không gian riêng tư.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = p.inkMuted
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("husband" to AppPrefs.partnerA(ctx), "wife" to AppPrefs.partnerB(ctx)).forEach { (id, label) ->
                    val isSelected = selected == id
                    val accent = if (id == "wife") p.coral else p.accent
                    val cardScale by animateFloatAsState(if (isSelected) 1.02f else 0.98f, spring(0.75f, 380f), label = "cardScale")
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { scaleX = cardScale; scaleY = cardScale },
                        elevated = isSelected,
                        radius = 22.dp,
                        accentGlow = if (isSelected) accent else null,
                        onClick = {
                            if (existing.isEmpty() || existing == id) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selected = id
                            }
                        },
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        DuotoneIcon(
                            icon = if (id == "wife") Icons.Rounded.Favorite else Icons.Rounded.Shield,
                            tint = accent,
                            size = 42.dp,
                            iconSize = 20.dp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.ink)
                        Text(if (id == "husband") "Tài khoản 1" else "Tài khoản 2", fontSize = 11.5.sp, color = p.inkMuted)
                    }
                }
            }

            GlassCard(radius = 22.dp, elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Mật khẩu") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (selected.isNotEmpty() && password.isNotEmpty() && !busy) onLogin(selected, password)
                        }),
                        trailingIcon = {
                            TextButton(onClick = { showPassword = !showPassword }) {
                                Text(if (showPassword) "Ẩn" else "Hiện", color = p.accent, fontWeight = FontWeight.Bold)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            unfocusedContainerColor = p.surface1,
                            focusedContainerColor = p.surface1,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedIndicatorColor = p.accent,
                            unfocusedTextColor = p.ink,
                            focusedTextColor = p.ink
                        )
                    )
                    if (errorMessage.isNotEmpty()) {
                        Text(errorMessage, color = p.coral, style = MaterialTheme.typography.bodyMedium)
                    }
                    MetallicButton(
                        text = if (busy) "Đang đăng nhập…" else "Vào không gian gia đình",
                        enabled = !busy && selected.isNotEmpty() && password.isNotEmpty(),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLogin(selected, password)
                        }
                    )
                }
            }
        }
    }
}
