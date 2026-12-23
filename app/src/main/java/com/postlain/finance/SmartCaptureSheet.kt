package com.postlain.finance

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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

fun resolveWeekday(todayVn: LocalDate, targetDayOfWeek: java.time.DayOfWeek): LocalDate {
    var d = todayVn
    for (i in 1..7) {
        val next = todayVn.plusDays(i.toLong())
        if (next.dayOfWeek == targetDayOfWeek) { d = next; break }
    }
    return d
}

fun parseSmartCapture(raw: String): ParsedCapture {
    val clean = raw.trim()
    val lower = clean.lowercase()
    val todayVn = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
    val amount = parseAmount(clean)
    val isPrivate = lower.contains("riêng") || lower.contains("cá nhân")
    val scope = if (isPrivate) "personal" else "shared"
    val date = when {
        lower.contains("hôm qua") -> todayVn.minusDays(1).toString()
        lower.contains("ngày mốt") || Regex("""\bmốt\b""").containsMatchIn(lower) -> todayVn.plusDays(2).toString()
        lower.contains("ngày mai") || lower.contains("mai ") || lower.endsWith("mai") -> todayVn.plusDays(1).toString()
        Regex("""(?:thứ\s*2|t2\b)""").containsMatchIn(lower) -> resolveWeekday(todayVn, java.time.DayOfWeek.MONDAY).toString()
        Regex("""(?:thứ\s*3|t3\b)""").containsMatchIn(lower) -> resolveWeekday(todayVn, java.time.DayOfWeek.TUESDAY).toString()
        Regex("""(?:thứ\s*4|t4\b)""").containsMatchIn(lower) -> resolveWeekday(todayVn, java.time.DayOfWeek.WEDNESDAY).toString()
        Regex("""(?:thứ\s*5|t5\b)""").containsMatchIn(lower) -> resolveWeekday(todayVn, java.time.DayOfWeek.THURSDAY).toString()
        Regex("""(?:thứ\s*6|t6\b)""").containsMatchIn(lower) -> resolveWeekday(todayVn, java.time.DayOfWeek.FRIDAY).toString()
        Regex("""(?:thứ\s*7|t7\b)""").containsMatchIn(lower) -> resolveWeekday(todayVn, java.time.DayOfWeek.SATURDAY).toString()
        Regex("""(?:chủ\s*nhật|cn\b)""").containsMatchIn(lower) -> resolveWeekday(todayVn, java.time.DayOfWeek.SUNDAY).toString()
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
        Regex("""họp|deadline|báo cáo|dự án|khách hàng|việc công ty|gửi mail|email|tăng ca|ca làm|làm thêm|đi làm|công ty|văn phòng|trực\b|\bot\b|lịch làm|phỏng vấn|kpi|chấm công|slide|demo|review|task|sếp""").containsMatchIn(lower) -> "career"
        Regex("""khám|uống thuốc|uống nước|tập|gym|chạy|ngủ|bác sĩ|nha sĩ|răng|tái khám|yoga|bơi|đi bộ|thuốc""").containsMatchIn(lower) -> "health"
        Regex("""mua |chợ|siêu thị|sữa|tạp hóa|order|shopee|lazada|tiki|đặt hàng""").containsMatchIn(lower) -> "shopping"
        Regex("""rửa chén|giặt|lau nhà|dọn|rác|sửa|bảo trì|điện|nước|internet|wifi|tiền nhà|nấu ăn|quét nhà|phơi đồ""").containsMatchIn(lower) -> "household"
        Regex("""hẹn|sinh nhật|kỷ niệm|du lịch|ăn tối cùng|phim|tặng quà|đi chơi|cà phê cùng""").containsMatchIn(lower) -> "relationship"
        Regex("""mục tiêu|học|sách|tiếng anh|ielts|khóa học|tiết kiệm""").containsMatchIn(lower) -> "goals"
        Regex("""giấy tờ|bảo hiểm|đăng kiểm|hợp đồng|cccd|hộ chiếu|bằng lái|thuế|gia hạn""").containsMatchIn(lower) -> "vault"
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
    onQuickSave: (JSONObject) -> Unit,
    onBatchSave: (List<JSONObject>) -> Unit = { items -> items.forEach(onQuickSave) }
) {
    val p = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current
    var modeTab by remember { mutableIntStateOf(0) } // 0: Ghi 1 câu, 1: Ghi nhiều dòng
    var input by remember { mutableStateOf("") }
    var batchText by remember { mutableStateOf("") }
    val parsed = remember(input) { parseSmartCapture(input) }
    var scopeOverride by remember { mutableStateOf<String?>(null) }
    val effectiveScope = scopeOverride ?: parsed.scope
    var speechError by remember { mutableStateOf("") }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
            if (modeTab == 1) batchText = (batchText.trimEnd() + "\n" + it).trim() else input = it
        }
    }

    fun payloadFor(item: ParsedCapture, scope: String): JSONObject =
        if (item.mode == "tx" && item.amount != null) {
            json(
                "op" to "put",
                "scope" to scope,
                "kind" to item.kind,
                "value" to item.amount,
                "category" to item.category,
                "account" to item.wallet,
                "date" to item.date,
                "note" to item.title
            )
        } else {
            json(
                "op" to "record",
                "kind" to "life",
                "scope" to scope,
                "domain" to item.domain,
                "assignee" to if (scope == "personal") "private" else "both",
                "name" to item.title,
                "value" to 0L,
                "due" to item.date,
                "time" to item.time,
                "remind" to true
            )
        }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = p.surface1,
        contentColor = p.ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ghi nhanh", style = MaterialTheme.typography.headlineMedium, color = p.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    runCatching {
                        speech.launch(
                            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form")
                        )
                    }.onFailure { speechError = "Máy chưa hỗ trợ giọng nói" }
                }) {
                    Icon(Icons.Rounded.Mic, "Giọng nói", tint = p.inkMuted, modifier = Modifier.size(21.dp))
                }
                IconButton(onClick = { onClose(); onEntry(json("scan" to true)) }) {
                    Icon(Icons.Rounded.DocumentScanner, "Quét hóa đơn", tint = p.inkMuted, modifier = Modifier.size(21.dp))
                }
            }

            GlassSegmentedBar(
                items = listOf("Một câu", "Nhiều dòng", "Chi tiết"),
                selectedIndex = modeTab,
                onSelect = { idx ->
                    if (idx == 2) {
                        onClose()
                        onEntry(json("kind" to "expense"))
                    } else {
                        modeTab = idx
                    }
                }
            )

            if (modeTab == 0) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(120) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("VD: phở 45k momo riêng · họp thứ 6 14:00", fontSize = 13.5.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.divider,
                        focusedTextColor = p.ink,
                        unfocusedTextColor = p.ink,
                        focusedContainerColor = p.surface2,
                        unfocusedContainerColor = p.surface2
                    )
                )

                if (speechError.isNotEmpty()) Text(speechError, color = p.coral, fontSize = 12.sp)

                if (input.isNotBlank()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPill(
                            label = if (parsed.mode == "tx") "${if (parsed.kind == "income") "Thu" else if (parsed.kind == "transfer") "Chuyển" else "Chi"} · ${parsed.amount?.let(::cash) ?: ""}"
                            else spaces.firstOrNull { it.key == parsed.domain }?.title ?: parsed.domain,
                            selected = true,
                            onClick = {}
                        )
                        GlassPill(
                            label = if (effectiveScope == "shared") "Chung" else "Riêng",
                            selected = effectiveScope == "personal",
                            accent = if (effectiveScope == "personal") p.coral else p.accent,
                            onClick = { scopeOverride = if (effectiveScope == "shared") "personal" else "shared" }
                        )
                        if (parsed.mode == "tx") {
                            GlassPill(label = parsed.category, selected = false, onClick = {})
                            GlassPill(label = parsed.wallet, selected = false, onClick = {})
                        } else if (parsed.time.isNotEmpty()) {
                            GlassPill(label = parsed.time, selected = false, onClick = {})
                        }
                    }

                    MetallicButton(
                        text = if (parsed.mode == "tx" && parsed.amount != null) "Lưu · ${cash(parsed.amount)}"
                        else "Thêm vào ${spaces.firstOrNull { it.key == parsed.domain }?.title ?: "Cuộc sống"}",
                        enabled = !busy,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onQuickSave(payloadFor(parsed, effectiveScope))
                            onClose()
                        }
                    )
                }
            } else {
                OutlinedTextField(
                    value = batchText,
                    onValueChange = { batchText = it.take(600) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                    placeholder = { Text("Mỗi dòng 1 khoản:\nĂn sáng 55k\nGửi xe 10k\nCà phê 45k momo", fontSize = 13.sp) },
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.divider,
                        focusedTextColor = p.ink,
                        unfocusedTextColor = p.ink,
                        focusedContainerColor = p.surface2,
                        unfocusedContainerColor = p.surface2
                    )
                )
                val parsedLines = remember(batchText) {
                    batchText.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { parseSmartCapture(it) }
                }
                MetallicButton(
                    text = if (parsedLines.isEmpty()) "Nhập ít nhất 1 dòng" else "Lưu ${parsedLines.size} khoản",
                    enabled = !busy && parsedLines.isNotEmpty(),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onBatchSave(parsedLines.map { item -> payloadFor(item, item.scope) })
                        onClose()
                    }
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = p.divider)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                listOf(
                    ("Chi" to Icons.Rounded.NorthEast) to { onClose(); onEntry(json("kind" to "expense")) },
                    ("Thu" to Icons.Rounded.SouthWest) to { onClose(); onEntry(json("kind" to "income")) },
                    ("Chuyển" to Icons.Rounded.SwapHoriz) to { onClose(); onEntry(json("kind" to "transfer")) },
                    ("Lịch" to Icons.Rounded.CalendarToday) to { onClose(); onNavigate(AppRoute.LifeDomain("time")) },
                    ("Việc nhà" to Icons.Rounded.CheckCircle) to { onClose(); onNavigate(AppRoute.LifeDomain("household")) },
                    ("Sức khỏe" to Icons.Rounded.FavoriteBorder) to { onClose(); onNavigate(AppRoute.LifeDomain("health")) }
                ).forEach { (meta, act) ->
                    Column(
                        Modifier.clickable(onClick = act).padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(meta.second, null, tint = p.inkMuted, modifier = Modifier.size(20.dp))
                        Text(meta.first, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.inkMuted, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
