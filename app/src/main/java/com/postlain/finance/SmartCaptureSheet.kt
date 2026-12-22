package com.postlain.finance

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postlain.finance.ui.theme.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

data class ParsedCapture(
    val mode: String,          // "tx" or "life"
    val domain: String,        // for life
    val kind: String,          // "expense" | "income" | "transfer"
    val amount: Long?,
    val category: String,
    val wallet: String,
    val scope: String,         // "shared" | "personal"
    val date: String,
    val time: String,
    val title: String
)

fun parseSmartCapture(raw: String): ParsedCapture {
    val clean = raw.trim()
    val lower = clean.lowercase()
    val todayVn = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
    val amount = parseAmount(clean)
    val isPrivate = lower.contains("riêng") || lower.contains("cá nhân")
    val scope = if (isPrivate) "personal" else "shared"
    val date = when {
        lower.contains("hôm qua") -> todayVn.minusDays(1).toString()
        lower.contains("ngày mai") || lower.contains("mai ") || lower.endsWith("mai") -> todayVn.plusDays(1).toString()
        else -> todayVn.toString()
    }
    val timeMatch = Regex("""(\d{1,2})(?::(\d{2})|h(\d{2})?)""").find(lower)
    val time = timeMatch?.let {
        val h = it.groupValues[1].toIntOrNull() ?: return@let ""
        val m = (it.groupValues[2].ifBlank { it.groupValues[3] }).toIntOrNull() ?: 0
        if (h in 0..23 && m in 0..59) "%02d:%02d".format(h, m) else ""
    } ?: ""

    val wallet = when {
        lower.contains("momo") -> "MoMo"
        lower.contains("zalopay") -> "ZaloPay"
        lower.contains("ngân hàng") || lower.contains("vcb") || lower.contains("mb") || lower.contains("acb") || lower.contains("tcb") -> "Ngân hàng"
        else -> "Tiền mặt"
    }

    val isLife = amount == null && clean.isNotBlank()
    val domain = when {
        Regex("mua |chợ|siêu thị|sữa|tạp hóa").containsMatchIn(lower) -> "shopping"
        Regex("khám|uống thuốc|uống nước|tập|gym|chạy|ngủ|bác sĩ|nha sĩ|răng").containsMatchIn(lower) -> "health"
        Regex("họp|deadline|báo cáo|dự án|khách hàng|việc công ty|gửi mail").containsMatchIn(lower) -> "career"
        Regex("rửa chén|giặt|lau nhà|dọn|rác|sửa|bảo trì").containsMatchIn(lower) -> "household"
        Regex("hẹn|sinh nhật|kỷ niệm|du lịch|ăn tối cùng|phim").containsMatchIn(lower) -> "relationship"
        Regex("mục tiêu|học|sách").containsMatchIn(lower) -> "goals"
        Regex("giấy tờ|bảo hiểm|đăng kiểm|hợp đồng|cccd|hộ chiếu").containsMatchIn(lower) -> "vault"
        time.isNotEmpty() -> "time"
        else -> "household"
    }
    val kind = when {
        Regex("nhận|thưởng|lương|hoàn tiền").containsMatchIn(lower) -> "income"
        Regex("chuyển ví|rút tiền").containsMatchIn(lower) -> "transfer"
        else -> "expense"
    }
    val cat = categoryFor(clean) ?: if (kind == "income") "Thu khác" else if (kind == "transfer") "Chuyển ví" else "Ăn uống"
    return ParsedCapture(
        mode = if (isLife) "life" else "tx",
        domain = domain,
        kind = kind,
        amount = amount,
        category = cat,
        wallet = wallet,
        scope = scope,
        date = date,
        time = time,
        title = clean.take(60)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartCaptureSheet(
    currentRoute: AppRoute,
    busy: Boolean,
    onClose: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onEntry: (JSONObject) -> Unit,
    onQuickSave: (JSONObject) -> Unit
) {
    val p = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current
    var input by remember { mutableStateOf("") }
    val parsed = remember(input) { parseSmartCapture(input) }
    var scopeOverride by remember { mutableStateOf<String?>(null) }
    val effectiveScope = scopeOverride ?: parsed.scope
    var speechError by remember { mutableStateOf("") }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { input = it }
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = p.canvas,
        contentColor = p.ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    AuraEyebrow("SMART CAPTURE")
                    Text("Ghi nhanh thông minh", style = MaterialTheme.typography.headlineMedium, color = p.ink)
                }
                IconButton(onClick = {
                    runCatching {
                        speech.launch(
                            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form")
                        )
                    }.onFailure { speechError = "Máy chưa hỗ trợ giọng nói" }
                }) {
                    Icon(Icons.Rounded.Mic, "Giọng nói", tint = p.emerald)
                }
                IconButton(onClick = { onClose(); onEntry(json("scan" to true)) }) {
                    Icon(Icons.Rounded.DocumentScanner, "Quét hóa đơn", tint = p.gold)
                }
            }

            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(120) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("VD: phở 45k momo riêng · họp thứ 6 14:00 · mua sữa") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = p.emerald,
                    unfocusedBorderColor = p.divider,
                    focusedTextColor = p.ink,
                    unfocusedTextColor = p.ink,
                    focusedContainerColor = p.surface1,
                    unfocusedContainerColor = p.surface1
                )
            )

            if (speechError.isNotEmpty()) Text(speechError, color = p.coral, fontSize = 12.sp)

            // Live Chip Preview
            if (input.isNotBlank()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPill(
                        label = if (parsed.mode == "tx") "${if (parsed.kind == "income") "Thu" else if (parsed.kind == "transfer") "Chuyển" else "Chi"} · ${parsed.amount?.let(::cash) ?: ""}"
                        else "Cuộc sống · ${spaces.firstOrNull { it.key == parsed.domain }?.title ?: parsed.domain}",
                        selected = true,
                        onClick = {}
                    )
                    GlassPill(
                        label = if (effectiveScope == "shared") "Chung" else "Riêng",
                        selected = effectiveScope == "personal",
                        accent = if (effectiveScope == "personal") p.gold else p.emerald,
                        onClick = { scopeOverride = if (effectiveScope == "shared") "personal" else "shared" }
                    )
                    if (parsed.mode == "tx") {
                        GlassPill(label = parsed.category, selected = false, onClick = {})
                        GlassPill(label = parsed.wallet, selected = false, onClick = {})
                    } else if (parsed.time.isNotEmpty()) {
                        GlassPill(label = parsed.time, selected = false, onClick = {})
                    }
                    GlassPill(label = parsed.date.takeLast(5), selected = false, onClick = {})
                }

                Button(
                    enabled = !busy,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.emerald, contentColor = p.onAccent),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (parsed.mode == "tx" && parsed.amount != null) {
                            onQuickSave(
                                json(
                                    "op" to "put",
                                    "scope" to effectiveScope,
                                    "kind" to parsed.kind,
                                    "value" to parsed.amount,
                                    "category" to parsed.category,
                                    "account" to parsed.wallet,
                                    "date" to parsed.date,
                                    "note" to parsed.title
                                )
                            )
                            onClose()
                        } else {
                            onQuickSave(
                                json(
                                    "op" to "record",
                                    "kind" to "life",
                                    "scope" to effectiveScope,
                                    "domain" to parsed.domain,
                                    "assignee" to if (effectiveScope == "personal") "private" else "both",
                                    "name" to parsed.title,
                                    "value" to 0L,
                                    "due" to parsed.date,
                                    "time" to parsed.time,
                                    "remind" to true
                                )
                            )
                            onClose()
                        }
                    }
                ) {
                    Text(
                        if (parsed.mode == "tx" && parsed.amount != null) "Lưu nhanh · ${cash(parsed.amount)}"
                        else "Thêm vào ${spaces.firstOrNull { it.key == parsed.domain }?.title ?: "Cuộc sống"}",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // 6 Quick Contextual Actions
            val actions = listOf(
                Triple("Khoản chi", Icons.Rounded.NorthEast) { onClose(); onEntry(json("kind" to "expense")) },
                Triple("Khoản thu", Icons.Rounded.SouthWest) { onClose(); onEntry(json("kind" to "income")) },
                Triple("Chuyển ví", Icons.Rounded.SwapHoriz) { onClose(); onEntry(json("kind" to "transfer")) },
                Triple("Lịch hẹn", Icons.Rounded.CalendarToday) { onClose(); onNavigate(AppRoute.LifeDomain("time")) },
                Triple("Việc nhà", Icons.Rounded.CheckCircle) { onClose(); onNavigate(AppRoute.LifeDomain("household")) },
                Triple("Sức khỏe", Icons.Rounded.FavoriteBorder) { onClose(); onNavigate(AppRoute.LifeDomain("health")) }
            )
            repeat(2) { r ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) { c ->
                        val (label, icon, act) = actions[r * 3 + c]
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            radius = 18.dp,
                            onClick = act,
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp)
                        ) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(icon, label, tint = if (r == 0) p.emerald else p.gold, modifier = Modifier.size(22.dp))
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.ink, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
