package com.postlain.finance

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postlain.finance.ui.theme.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LifeSpace(val tab: Int, val key: String, val title: String, val icon: ImageVector, val sub: String)

// Exactly 11 Life domains (removed duplicate "finance" tab=19 which lives in Money space)
val spaces = listOf(
    LifeSpace(20, "time", "Lịch trình", Icons.Rounded.CalendarToday, "Lịch hẹn, ca làm"),
    LifeSpace(21, "household", "Việc nhà", Icons.Rounded.CheckCircle, "Phân công, bảo trì"),
    LifeSpace(22, "health", "Sức khỏe", Icons.Rounded.FavoriteBorder, "Thói quen, lịch khám"),
    LifeSpace(23, "career", "Công việc", Icons.Rounded.WorkOutline, "Dự án, việc cần làm"),
    LifeSpace(24, "shopping", "Mua sắm", Icons.Rounded.ShoppingBag, "Danh sách và dự chi"),
    LifeSpace(25, "relationship", "Hai chúng ta", Icons.Rounded.People, "Kỷ niệm, thời gian chung"),
    LifeSpace(26, "goals", "Mục tiêu", Icons.Rounded.Flag, "Kế hoạch và tiến độ"),
    LifeSpace(27, "vault", "Kho tài liệu", Icons.Rounded.FolderOpen, "Giấy tờ, hạn, tệp"),
    LifeSpace(28, "lifestyle", "Trải nghiệm", Icons.Rounded.Explore, "Bữa ăn, chuyến đi"),
    LifeSpace(29, "automation", "Tự động hóa", Icons.Rounded.NotificationsActive, "Nhắc theo điều kiện"),
    LifeSpace(31, "knowledge", "Ghi chú", Icons.Rounded.EditNote, "Ý tưởng, kiến thức")
)

data class LifeRow(val scope: String, val item: JSONObject)

fun lifeRows(data: JSONObject): List<LifeRow> = listOf("shared", "personal").flatMap { scope ->
    data.optJSONObject(scope)?.optJSONArray("records").rows().filter { it.optString("kind") == "life" }.map { LifeRow(scope, it) }
}

fun dueDay(v: JSONObject) = if (v.isNull("due")) "" else v.optString("due")
fun lifeTarget(domain: String) = if (domain == "finance") 19 else spaces.firstOrNull { it.key == domain }?.tab ?: 20
fun myItem(v: JSONObject, by: String) = v.optString("assignee") in listOf("both", "private", by)

@Composable
fun SectionTitle(s: String, action: String = "", go: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = LocalGlassPalette.current.ink)
        if (action.isNotEmpty()) TextButton(onClick = go) { Text(action, color = LocalGlassPalette.current.emerald) }
    }
}

@Composable
fun Shortcut(s: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalGlassPalette.current
    GlassCard(
        modifier = modifier,
        radius = 18.dp,
        onClick = onClick,
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp)
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, null, Modifier.size(22.dp), tint = p.emerald)
            Text(s, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.ink, maxLines = 1)
        }
    }
}

@Composable
fun TodaySpace(
    data: JSONObject,
    state: JSONObject,
    go: (Int) -> Unit,
    entry: (JSONObject) -> Unit,
    send: (JSONObject) -> Unit = {}
) {
    val p = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current
    val r = data.latest()
    val now = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
    val hour = LocalTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).hour
    val by = data.optString("by")
    val allLife = lifeRows(data)
    val agenda = allLife
        .filter { !it.item.optBoolean("done") && dueDay(it.item).isNotBlank() && dueDay(it.item) <= now.toString() && myItem(it.item, by) }
        .sortedWith(compareBy<LifeRow> { dueDay(it.item) }.thenBy { it.item.optString("time") })
    val legacy = familyRows(data).filter { !it.optBoolean("done") && dueDay(it).isNotBlank() && dueDay(it) <= now.toString() }
    val ctx = LocalContext.current
    val pref = ctx.getSharedPreferences("display", 0)
    var hide by remember { mutableStateOf(pref.getBoolean("hide", false)) }

    val sharedExpenses = data.list(0, "rows").filter { it.optString("kind") == "expense" }
    val sparkPoints = remember(sharedExpenses.size, now) {
        (6 downTo 0).map { off ->
            val d = now.minusDays(off.toLong()).toString()
            sharedExpenses.filter { it.optString("date") == d }.sumOf { it.optLong("value") }
        }
    }
    val todaySpent = sparkPoints.lastOrNull() ?: 0L
    val hints = state.optJSONArray("hints").rows()
    val smartAlerts = data.optJSONArray("insights").rows().ifEmpty { data.optJSONArray("advice").rows() }
        .filter { it.optInt("priority") > 0 }.take(2)

    Form {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("vi", "VN"))),
                color = p.inkMuted,
                fontSize = 12.5.sp
            )
            Text(
                when (hour) { in 5..10 -> "Chào buổi sáng"; in 11..17 -> "Hôm nay của mình"; else -> "Chào buổi tối" },
                style = MaterialTheme.typography.headlineLarge,
                color = p.ink
            )
        }

        // Google-Style Dark Metallic Hero Balance Card
        MetallicHeroCard(
            radius = 24.dp,
            onClick = { go(if (r == null) 3 else 19) }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Có thể chi hôm nay", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xCCFFFFFF))
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { hide = !hide; pref.edit().putBoolean("hide", hide).apply() },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(if (hide) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Ẩn số tiền", tint = Color(0xDDFFFFFF), modifier = Modifier.size(18.dp))
                }
            }
            if (r != null) {
                AnimatedMoneyText(
                    value = r.optLong("safeToday"),
                    hidden = hide,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp),
                    color = Color.White
                )
            } else {
                Text("Chưa chốt kỳ lương", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
            Spacer(Modifier.height(10.dp))
            if (r != null && !hide) {
                val remaining = r.optInt("remaining").coerceAtLeast(0)
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Khả dụng sau dự trù", fontSize = 10.5.sp, color = Color(0xB3FFFFFF))
                        Text(cash(r.optLong("free")), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6EE7B7))
                    }
                    Column(Modifier.weight(0.8f)) {
                        Text("Chi hôm nay", fontSize = 10.5.sp, color = Color(0xB3FFFFFF))
                        Text(cash(todaySpent), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Tới kỳ lương", fontSize = 10.5.sp, color = Color(0xB3FFFFFF))
                        Text("$remaining ngày", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC7D2FE))
                    }
                }
            } else {
                Text(
                    if (r == null) "Chạm để nhập lương và chia kế hoạch tháng này ›" else "Đã bật chế độ ẩn số dư",
                    fontSize = 12.sp,
                    color = Color(0xCCFFFFFF)
                )
            }
        }

        // 4 Colorful Duotone Quick Action Buttons (MoMo Clarity + Metallic Craft)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple("Ghi thu chi", Icons.Rounded.ReceiptLong, Color(0xFFFB923C)) to { entry(json("kind" to "expense")) },
                Triple("Thêm việc", Icons.Rounded.HomeWork, Color(0xFFFBBF24)) to { go(21) },
                Triple("Ví & Quỹ", Icons.Rounded.AccountBalanceWallet, Color(0xFF38BDF8)) to { go(5) },
                Triple("Chia lương", Icons.Rounded.PieChart, Color(0xFFA855F7)) to { go(3) }
            ).forEach { (meta, act) ->
                GlassCard(
                    modifier = Modifier.weight(1f),
                    radius = 18.dp,
                    onClick = act,
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp)
                ) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DuotoneIcon(meta.second, meta.third, size = 38.dp, iconSize = 19.dp, radius = 12.dp)
                        Text(meta.first, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Real Bank Notifications Banner
        if (hints.isNotEmpty()) {
            GlassCard(radius = 20.dp, accentGlow = p.accent, onClick = { go(34) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DuotoneIcon(Icons.Rounded.AccountBalance, p.emerald)
                    Column(Modifier.weight(1f)) {
                        Text("Có ${hints.size} biến động ngân hàng mới", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = p.accent)
                        Text("Chạm để kiểm tra và duyệt ghi sổ 1 chạm", fontSize = 12.sp, color = p.inkMuted)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = p.inkSubtle)
                }
            }
        }

        // Smart Attention
        if (smartAlerts.isNotEmpty()) {
            SectionTitle("Gợi ý thông minh", "Thông báo") { go(34) }
            smartAlerts.forEach { a ->
                val sevColor = if (a.optInt("priority") >= 3) p.coral else p.gold
                GlassCard(radius = 20.dp, accentGlow = sevColor, onClick = { go(a.optInt("target", 19)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DuotoneIcon(Icons.Rounded.AutoAwesome, sevColor, size = 34.dp, iconSize = 18.dp)
                        Column(Modifier.weight(1f)) {
                            Text(a.optString("title"), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink)
                            if (!hide) {
                                Text(a.optString("body").ifBlank { a.optString("detail") }, fontSize = 12.5.sp, color = p.inkMuted)
                            }
                        }
                    }
                }
            }
        }

        // 1-Tap Live Agenda
        SectionTitle("Việc hôm nay & Lịch hẹn", "Xem lịch") { go(20) }
        if (agenda.isEmpty() && legacy.isEmpty()) {
            GlassCard(radius = 20.dp) {
                Text("Hôm nay đang thoáng", fontWeight = FontWeight.Bold, color = p.ink)
                Text("Chưa có lịch hẹn hay việc nhà đến hạn. Chạm nút (+) bên dưới để thêm nhanh.", fontSize = 13.sp, color = p.inkMuted)
            }
        } else {
            GlassCard(radius = 22.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                agenda.take(6).forEachIndexed { i, row ->
                    val item = row.item
                    Row(
                        Modifier.fillMaxWidth().clickable { go(lifeTarget(item.optString("domain"))) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.optBoolean("done"),
                            onCheckedChange = { checked ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                send(JSONObject(item.toString()).put("op", "record").put("scope", row.scope).put("done", checked))
                            }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(item.optString("name"), fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 1)
                            Text(
                                listOf(
                                    item.optString("time").ifBlank { dueDay(item).takeLast(5) },
                                    if (row.scope == "shared") "Gia đình" else "Riêng tôi"
                                ).joinToString(" · "),
                                fontSize = 12.sp,
                                color = p.inkMuted
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = p.inkSubtle, modifier = Modifier.size(18.dp))
                    }
                    if (i < agenda.take(6).lastIndex) HorizontalDivider(color = p.divider)
                }
            }
        }

        if (legacy.isNotEmpty()) TextButton(onClick = { go(18) }) { Text("Còn ${legacy.size} việc và hóa đơn từ sổ cũ ›", color = p.gold, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun UsSpace(data: JSONObject, go: (Int) -> Unit) {
    val p = LocalGlassPalette.current
    val ctx = LocalContext.current
    val by = data.optString("by")
    val nameA = AppPrefs.partnerA(ctx)
    val nameB = AppPrefs.partnerB(ctx)
    val me = if (by == "B") nameB else nameA
    val shared = lifeRows(data).filter { it.scope == "shared" }
    val now = today()
    val relationship = shared.filter { it.item.optString("domain") == "relationship" }
    val goals = shared.filter { it.item.optString("domain") == "goals" }
    val upcoming = shared.filter { !it.item.optBoolean("done") && dueDay(it.item).isNotBlank() && dueDay(it.item) >= now }
        .sortedBy { dueDay(it.item) }.take(5)
    val fairness = data.optJSONObject("fairness")
    val shareABps = fairness?.optJSONObject("contribution")?.optInt("shareABps", 5000) ?: 5000
    val choresA = fairness?.optJSONObject("choresDone")?.optInt("A", 0) ?: 0
    val choresB = fairness?.optJSONObject("choresDone")?.optInt("B", 0) ?: 0

    Form {
        // Complete Personal & Couple Metallic Profile Hero
        MetallicHeroCard(radius = 24.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(p.metallicBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(me.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(me, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        GlassBadge("✓ Đã bảo vệ", color = Color(0xFF34D399))
                    }
                    Text("Gia đình $nameA & $nameB", fontSize = 12.5.sp, color = Color(0xCCFFFFFF))
                    Text("Mã hóa AES-GCM · Đồng bộ thời gian thực", fontSize = 11.sp, color = Color(0x99FFFFFF))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { go(6) },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cài đặt hệ thống", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 9.dp, horizontal = 12.dp))
                }
                Surface(
                    onClick = { go(34) },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Thông báo & Bank", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 9.dp, horizontal = 12.dp))
                }
            }
        }

        // Security & Deep Utilities Strip
        GlassCard(radius = 22.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("An toàn & Tiện ích nâng cao", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = p.ink)
                GlassBadge("An toàn", color = p.emerald)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("14 Bank", Icons.Rounded.AccountBalance, p.emerald) to { go(6) },
                    Triple("Báo cáo", Icons.Rounded.BarChart, p.accent) to { go(7) },
                    Triple("Tính vay", Icons.Rounded.Calculate, p.gold) to { go(9) },
                    Triple("Thùng rác", Icons.Rounded.DeleteOutline, p.coral) to { go(33) }
                ).forEach { (meta, act) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.surface2).clickable(onClick = act).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        DuotoneIcon(meta.second, meta.third, size = 34.dp, iconSize = 17.dp, radius = 10.dp)
                        Text(meta.first, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1)
                    }
                }
            }
        }

        // Couple Fairness & Salary Split
        GlassCard(radius = 22.dp, onClick = { go(3) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Nhịp đồng hành & Chia lương", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = p.ink)
                Text("Chi tiết ›", color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("$nameA · ${shareABps / 100}%", Modifier.weight(1f), fontSize = 12.5.sp, color = p.accent, fontWeight = FontWeight.Bold)
                Text("$nameB · ${(10000 - shareABps) / 100}%", fontSize = 12.5.sp, color = p.coral, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)) {
                val wA = shareABps.coerceIn(500, 9500).toFloat()
                Box(Modifier.weight(wA).fillMaxHeight().background(p.accent))
                Box(Modifier.weight(10000f - wA).fillMaxHeight().background(p.coral))
            }
            Spacer(Modifier.height(8.dp))
            Text("Việc nhà hoàn thành: $nameA $choresA · $nameB $choresB", fontSize = 12.5.sp, color = p.inkMuted)
        }

        // Milestones & Shared Goals
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassCard(Modifier.weight(1f), radius = 20.dp, onClick = { go(25) }) {
                DuotoneIcon(Icons.Rounded.Favorite, p.coral, size = 36.dp, iconSize = 18.dp)
                Spacer(Modifier.height(8.dp))
                Text("${relationship.size} kỷ niệm", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                Text("Khoảnh khắc & hẹn hò", fontSize = 11.5.sp, color = p.inkMuted)
            }
            GlassCard(Modifier.weight(1f), radius = 20.dp, onClick = { go(26) }) {
                DuotoneIcon(Icons.Rounded.Flag, p.emerald, size = 36.dp, iconSize = 18.dp)
                Spacer(Modifier.height(8.dp))
                Text("${goals.count { !it.item.optBoolean("done") }} mục tiêu", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                Text("Đang cùng thực hiện", fontSize = 11.5.sp, color = p.inkMuted)
            }
        }

        if (upcoming.isNotEmpty()) {
            AuraSection("Lịch chung sắp tới")
            GlassCard(radius = 22.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                upcoming.forEachIndexed { idx, row ->
                    Row(
                        Modifier.fillMaxWidth().clickable { go(lifeTarget(row.item.optString("domain"))) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(dueDay(row.item).takeLast(5), Modifier.width(52.dp), fontSize = 12.sp, color = p.accent, fontWeight = FontWeight.Bold)
                        Column(Modifier.weight(1f)) {
                            Text(row.item.optString("name"), fontWeight = FontWeight.SemiBold, color = p.ink)
                            Text(spaces.firstOrNull { it.key == row.item.optString("domain") }?.title ?: "Chung", fontSize = 12.sp, color = p.inkMuted)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = p.inkSubtle)
                    }
                    if (idx < upcoming.lastIndex) HorizontalDivider(color = p.divider)
                }
            }
        }
    }
}

@Composable
fun SpaceIndex(data: JSONObject? = null, go: (Int) -> Unit) {
    val p = LocalGlassPalette.current
    var q by rememberSaveable { mutableStateOf("") }
    fun norm(s: String) = java.text.Normalizer.normalize(s.lowercase().replace('đ', 'd'), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    val lifeCounts = remember(data?.toString()) {
        data?.let { d -> lifeRows(d).filter { !it.item.optBoolean("done") }.groupingBy { it.item.optString("domain") }.eachCount() } ?: emptyMap()
    }
    fun spaceTint(key: String): Color = when (key) {
        "time" -> Color(0xFF60A5FA)
        "household" -> Color(0xFFFBBF24)
        "health" -> Color(0xFF34D399)
        "career" -> Color(0xFFA78BFA)
        "shopping" -> Color(0xFFFB923C)
        "relationship" -> Color(0xFFFB7185)
        "goals" -> Color(0xFF38BDF8)
        "vault" -> Color(0xFF818CF8)
        "lifestyle" -> Color(0xFFF472B6)
        "automation" -> Color(0xFF2DD4BF)
        else -> Color(0xFFC084FC)
    }

    Form {
        AuraEyebrow("CUỘC SỐNG GIA ĐÌNH")
        Heading("Cuộc sống")
        Text("Lịch trình, việc nhà, sức khỏe, mua sắm và giấy tờ quan trọng.", color = p.inkMuted, fontSize = 13.sp)
        Field("Tìm phân hệ hoặc tiện ích…", q) { q = it }

        val filtered = spaces.filter { norm(it.title + " " + it.sub).contains(norm(q)) }
        filtered.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { sp ->
                    val count = lifeCounts[sp.key] ?: 0
                    val tint = spaceTint(sp.key)
                    GlassCard(Modifier.weight(1f), radius = 22.dp, onClick = { go(sp.tab) }, contentPadding = PaddingValues(15.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DuotoneIcon(sp.icon, tint, size = 38.dp, iconSize = 20.dp, radius = 12.dp)
                            Spacer(Modifier.weight(1f))
                            if (count > 0) GlassBadge("$count", tint)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(sp.title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1)
                        Text(sp.sub, fontSize = 11.5.sp, color = p.inkMuted, maxLines = 1)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        val tools = listOf(
            "Giao dịch" to 1, "Kỳ lương & chia tiền" to 3, "Ví và tài sản" to 5,
            "Báo cáo" to 7, "Dự báo" to 8, "Công cụ tính" to 9,
            "Thùng rác khôi phục" to 33, "Sổ gia đình cũ" to 18
        ).filter { norm(it.first).contains(norm(q)) }

        if (tools.isNotEmpty()) {
            SectionTitle("Tiện ích nhanh")
            GlassCard(radius = 20.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                tools.forEachIndexed { idx, (s, id) ->
                    Row(Modifier.fillMaxWidth().clickable { go(id) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(s, Modifier.weight(1f), color = p.ink, fontWeight = FontWeight.Medium)
                        Icon(Icons.Rounded.ChevronRight, null, tint = p.inkSubtle, modifier = Modifier.size(18.dp))
                    }
                    if (idx < tools.lastIndex) HorizontalDivider(color = p.divider)
                }
            }
        }
        if (filtered.isEmpty() && tools.isEmpty()) Text("Không tìm thấy chức năng.", color = p.inkMuted)
        Spacer(Modifier.height(84.dp))
    }
}

@Composable
fun TrashScreen(data: JSONObject, busy: Boolean, send: (JSONObject) -> Unit) {
    val p = LocalGlassPalette.current
    val sharedEntries = data.list(0, "trash")
    val personalEntries = data.list(1, "trash")
    val sharedRecords = data.list(0, "recordTrash")
    val personalRecords = data.list(1, "recordTrash")
    val total = sharedEntries.size + personalEntries.size + sharedRecords.size + personalRecords.size
    Form {
        AuraEyebrow("KHÔI PHỤC")
        Heading("Thùng rác")
        if (total == 0) {
            AuraEmpty("Thùng rác trống", "Mọi giao dịch và mục cuộc sống đã xóa sẽ nằm ở đây để bạn khôi phục khi cần.")
        } else {
            listOf("shared" to sharedRecords, "personal" to personalRecords).forEach { (scope, list) ->
                list.forEach { rec ->
                    GlassCard(radius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rec.optString("name"), fontWeight = FontWeight.SemiBold, color = p.ink)
                                Text("${if (scope == "shared") "Gia đình" else "Riêng tôi"} · ${rec.optString("domain").ifBlank { rec.optString("kind") }}", fontSize = 12.sp, color = p.inkMuted)
                            }
                            TextButton(enabled = !busy, onClick = { send(json("op" to "restore_record", "scope" to scope, "id" to rec.optString("id"))) }) {
                                Text("Khôi phục", color = p.emerald)
                            }
                        }
                    }
                }
            }
            listOf("shared" to sharedEntries, "personal" to personalEntries).forEach { (scope, list) ->
                list.forEach { tx ->
                    GlassCard(radius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${tx.optString("category")} · ${tx.money("value")}", fontWeight = FontWeight.SemiBold, color = p.ink)
                                Text("${tx.optString("date")} · ${if (scope == "shared") "Gia đình" else "Riêng tôi"}", fontSize = 12.sp, color = p.inkMuted)
                            }
                            TextButton(enabled = !busy, onClick = { send(json("op" to "restore", "scope" to scope, "id" to tx.optString("id"))) }) {
                                Text("Khôi phục", color = p.emerald)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(84.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateMenu(onClose: () -> Unit, go: (Int) -> Unit, entry: (JSONObject) -> Unit) {
    SmartCaptureSheet(
        currentRoute = AppRoute.Today,
        busy = false,
        onClose = onClose,
        onNavigate = { go(it.legacyTab) },
        onEntry = entry,
        onQuickSave = { b -> entry(b) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeModule(sp: LifeSpace, data: JSONObject, busy: Boolean, send: (JSONObject) -> Unit, entry: (JSONObject) -> Unit, go: (Int) -> Unit) {
    val ctx = LocalContext.current
    val io = rememberCoroutineScope()
    val feedback = LocalHapticFeedback.current
    val p = LocalGlassPalette.current
    val by = data.optString("by")
    var scope by rememberSaveable(sp.key) { mutableIntStateOf(if (sp.key in listOf("health", "career", "vault", "knowledge")) 1 else 0) }
    var filter by rememberSaveable(sp.key) { mutableIntStateOf(0) }
    var editor by remember { mutableStateOf<JSONObject?>(null) }
    var show by remember { mutableStateOf(false) }
    var select by remember { mutableStateOf<JSONObject?>(null) }
    var status by remember { mutableStateOf("") }
    var outputId by remember { mutableStateOf("") }
    var outputScope by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) io.launch {
            status = "Đang tải tệp…"
            status = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = Store(ctx).getDocument(outputScope, outputId)
                    ctx.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
                    "Đã lưu tệp"
                }.getOrDefault("Không tải được tệp")
            }
        }
    }
    val all = lifeRows(data).filter { it.item.optString("domain") == sp.key && it.scope == lanes[scope] }
    val list = all.map { it.item }.filter { filter == 0 || filter == 1 && !it.optBoolean("done") || filter == 2 && it.optBoolean("done") }
        .sortedWith(compareBy<JSONObject> { it.optBoolean("done") }.thenBy { dueDay(it).ifBlank { "9999" } }.thenBy { it.optString("time") })
    Form {
        AuraEyebrow(sp.key)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(sp.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, color = p.ink)
            FilledIconButton(
                onClick = { editor = null; show = true },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = p.emerald, contentColor = p.onAccent)
            ) { Icon(Icons.Rounded.Add, "Thêm") }
        }
        Choices(listOf("Gia đình", "Riêng tôi"), scope) { scope = it }
        if (sp.key == "shopping") Line("Tổng dự chi chưa mua", cash(all.filterNot { it.item.optBoolean("done") }.sumOf { it.item.optLong("value") }))
        if (sp.key == "goals") TextButton(onClick = { go(13) }) { Text("Mục tiêu tiết kiệm tài chính →", color = p.emerald) }
        if (sp.key == "household" || sp.key == "time" || sp.key == "shopping") TextButton(onClick = { go(18) }) { Text("Xem lịch và việc từ sổ cũ", color = p.gold) }
        if (sp.key == "automation") Text("Quy tắc bật sẽ tạo gợi ý và nhắc nhở thông minh. Không tự chuyển tiền.", fontSize = 13.sp, color = p.inkMuted)
        if (sp.key == "health") Text("Ghi nhật ký, thói quen và lịch khám. Không thay thế tư vấn y tế.", fontSize = 13.sp, color = p.inkMuted)
        if (sp.key == "time") {
            val now = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(7) { i ->
                    val d = now.plusDays(i.toLong())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d.dayOfWeek.name.take(3), fontSize = 10.sp, color = p.inkMuted)
                        Surface(
                            color = if (i == 0) p.emerald else p.surface1,
                            contentColor = if (i == 0) p.onAccent else p.ink,
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(d.dayOfMonth.toString(), Modifier.padding(9.dp), fontWeight = FontWeight.SemiBold) }
                        Text(all.count { dueDay(it.item) == d.toString() }.toString(), fontSize = 11.sp, color = p.inkMuted)
                    }
                }
            }
        }
        Choices(listOf("Tất cả", "Chưa xong", "Đã xong"), filter) { filter = it }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = p.emerald)
        if (list.isEmpty()) AuraEmpty("Chưa có gì ở đây", "Thêm mục đầu tiên, POSTLAIN sẽ đưa nó vào đúng ngữ cảnh khi cần.", "Thêm đầu tiên") { editor = null; show = true }
        list.forEach { v ->
            val mine = v.optString("by") == by
            val canDone = mine || myItem(v, by)
            GlassCard(radius = 18.dp, onClick = { select = v }, contentPadding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sp.key !in listOf("knowledge", "vault", "relationship")) {
                        Checkbox(
                            checked = v.optBoolean("done"),
                            enabled = !busy && canDone,
                            onCheckedChange = {
                                feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                send(JSONObject(v.toString()).put("op", "record").put("scope", lanes[scope]).put("done", it))
                            }
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(v.optString("name"), fontWeight = FontWeight.Medium, fontSize = 15.5.sp, color = p.ink)
                        val due = dueDay(v)
                        val info = listOf(due, v.optString("time"), when (v.optString("assignee")) { "A" -> "Chồng"; "B" -> "Vợ"; "both" -> "Cả hai"; else -> "Riêng tôi" })
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        Text(info, fontSize = 12.sp, color = if (due.isNotBlank() && due < today() && !v.optBoolean("done")) p.coral else p.inkMuted)
                        if (sp.key == "goals" && v.optLong("value") > 0) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (v.optLong("saved").toDouble() / v.optLong("value")).toFloat().coerceIn(0f, 1f) },
                                color = p.emerald, trackColor = p.divider,
                                modifier = Modifier.fillMaxWidth().clip(CircleShape)
                            )
                            Text("${v.optLong("saved")} / ${v.optLong("value")}", fontSize = 12.sp, color = p.inkMuted)
                        }
                        if (sp.key == "shopping" && v.optLong("value") > 0) Text(cash(v.optLong("value")), fontSize = 13.5.sp, color = p.gold)
                        if (v.optString("note").isNotEmpty()) Text(v.optString("note").take(95), fontSize = 12.5.sp, maxLines = 2, color = p.inkMuted)
                        if (v.optString("attachment").isNotEmpty()) Text("Có tệp đính kèm", fontSize = 11.5.sp, color = p.emerald)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = p.inkSubtle, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(84.dp))
    }
    select?.let { v ->
        AlertDialog(
            onDismissRequest = { select = null },
            title = { Text(v.optString("name")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (v.optString("note").isNotBlank()) Text(v.optString("note"))
                    if (v.optString("attachment").isNotBlank()) TextButton(onClick = { outputId = v.optString("attachment"); outputScope = lanes[scope]; export.launch("Postlain-" + v.optString("name").take(45)); select = null }) { Text("Lưu tệp về máy") }
                    if (sp.key == "shopping") TextButton(onClick = { entry(json("scope" to lanes[scope], "value" to v.optLong("value"), "category" to "Mua sắm", "note" to v.optString("name"))); select = null }) { Text("Ghi chi") }
                    if (dueDay(v).isNotEmpty()) TextButton(onClick = {
                        val date = LocalDate.parse(dueDay(v))
                        val time = runCatching { LocalTime.parse(v.optString("time")) }.getOrDefault(LocalTime.of(9, 0))
                        val start = date.atTime(time).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli()
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI).putExtra(android.provider.CalendarContract.Events.TITLE, v.optString("name")).putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, start).putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, start + 3600000)) }
                    }) { Text("Thêm vào lịch Android") }
                    if (v.optString("by") == by) TextButton(onClick = { editor = v; show = true; select = null }) { Text("Chỉnh sửa") }
                }
            },
            confirmButton = { TextButton(onClick = { select = null }) { Text("Đóng") } },
            dismissButton = { if (v.optString("by") == by) TextButton(enabled = !busy, onClick = { send(json("op" to "remove", "scope" to lanes[scope], "id" to v.optString("id"))); select = null }) { Text("Chuyển vào thùng rác", color = p.coral) } }
        )
    }
    if (show) ModalBottomSheet(onDismissRequest = { show = false }) {
        LifeEditor(sp, editor, lanes[scope], busy, { show = false }) { send(it); show = false }
    }
}

@Composable
fun LifeEditor(sp: LifeSpace, old: JSONObject?, lane: String, busy: Boolean, close: () -> Unit, submit: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    val io = rememberCoroutineScope()
    var name by remember { mutableStateOf(old?.optString("name") ?: "") }
    var note by remember { mutableStateOf(old?.optString("note") ?: "") }
    var due by remember { mutableStateOf(old?.let { dueDay(it) } ?: "") }
    var time by remember { mutableStateOf(old?.optString("time") ?: "") }
    var assignee by remember { mutableIntStateOf(listOf("both", "A", "B").indexOf(old?.optString("assignee")).coerceAtLeast(0)) }
    var repeat by remember { mutableIntStateOf(listOf("none", "daily", "weekly", "monthly").indexOf(old?.optString("repeat")).coerceAtLeast(0)) }
    var remind by remember { mutableStateOf(old?.optBoolean("remind") ?: true) }
    var value by remember { mutableStateOf(old?.optLong("value")?.toString() ?: "") }
    var saved by remember { mutableStateOf(old?.optLong("saved")?.toString() ?: "") }
    var rule by remember { mutableIntStateOf(listOf("due", "daily-budget", "weekly-review").indexOf(old?.optString("rule")).coerceAtLeast(0)) }
    var attachment by remember { mutableStateOf(old?.optString("attachment") ?: "") }
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) io.launch {
            uploading = true
            error = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = ctx.contentResolver.getType(uri) ?: ""
                    require(mime in listOf("application/pdf", "image/jpeg", "image/png", "text/plain"))
                    val bytes = ctx.contentResolver.openInputStream(uri)!!.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) { val n = input.read(buffer); if (n < 0) break; out.write(buffer, 0, n); require(out.size() <= 2097152) }
                        out.toByteArray()
                    }
                    Store(ctx).uploadDocument(lane, bytes, mime)
                }.fold(onSuccess = { id -> withContext(Dispatchers.Main) { attachment = id }; "Đã tải tệp" }, onFailure = { "Tệp phải là PDF, JPG, PNG hoặc TXT tối đa 2 MB. Kiểm tra kết nối." })
            }
            uploading = false
        }
    }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(if (old == null) "Thêm " + sp.title.lowercase() else "Chỉnh sửa")
        Text(if (lane == "shared") "Hai vợ chồng đều xem được" else "Chỉ hồ sơ của bạn", fontSize = 13.sp)
        Field("Tên", name) { name = it.take(60) }
        OutlinedTextField(note, { note = it.take(4000) }, modifier = Modifier.fillMaxWidth(), label = { Text("Nội dung") }, minLines = 2, maxLines = 6)
        if (lane == "shared") Choices(listOf("Cả hai", "Chồng", "Vợ"), assignee) { assignee = it }
        if (sp.key != "knowledge") {
            Field("Ngày · YYYY-MM-DD (tùy chọn)", due) { due = it.take(10) }
            Field("Giờ · HH:mm", time) { time = it.take(5) }
            if (sp.key != "vault") Choices(listOf("Một lần", "Hàng ngày", "Hàng tuần", "Hàng tháng"), repeat) { repeat = it }
            Row(verticalAlignment = Alignment.CenterVertically) { Switch(remind, { remind = it }); Text("  Nhắc nhở") }
        }
        if (sp.key == "shopping") Field("Dự chi (đồng)", value, number = true) { value = it }
        if (sp.key == "goals") { Field("Mức cần đạt", value, number = true) { value = it }; Field("Đã thực hiện", saved, number = true) { saved = it } }
        if (sp.key == "automation") Choices(listOf("Đến hạn", "Hạn mức mỗi ngày", "Tổng kết Chủ nhật"), rule) { rule = it }
        if (sp.key == "vault") {
            OutlinedButton(enabled = !uploading, onClick = { file.launch("*/*") }) { Text(if (attachment.isBlank()) "Đính kèm tệp" else "Thay tệp") }
            if (attachment.isNotBlank()) Text("Đã đính kèm")
        }
        if (error.isNotBlank()) Text(error, fontSize = 13.sp)
        val valid = runCatching { if (due.isNotBlank()) LocalDate.parse(due); if (time.isNotBlank()) LocalTime.parse(time); true }.getOrDefault(false)
        Button(
            enabled = !busy && !uploading && valid && name.isNotBlank() && (repeat == 0 || due.isNotBlank()) && (due.isBlank() || due.startsWith("20") && due.length == 10) && (time.isBlank() || time.length == 5) && (value.toLongOrNull() ?: 0) <= 1000000000000L && (saved.toLongOrNull() ?: 0) <= 1000000000000L,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                val b = json(
                    "op" to "record", "kind" to "life", "scope" to lane, "domain" to sp.key, "name" to name.trim(), "note" to note,
                    "value" to (value.toLongOrNull() ?: 0L), "saved" to (saved.toLongOrNull() ?: 0L), "assignee" to if (lane == "personal") "private" else listOf("both", "A", "B")[assignee],
                    "time" to time, "repeat" to listOf("none", "daily", "weekly", "monthly")[repeat], "rule" to listOf("due", "daily-budget", "weekly-review")[rule], "remind" to remind, "attachment" to attachment
                )
                if (due.isNotBlank()) b.put("due", due)
                if (old != null) b.put("id", old.getString("id")).put("done", old.optBoolean("done"))
                submit(b)
            }
        ) { Text("Lưu") }
        TextButton(onClick = close) { Text("Hủy") }
    }
}
