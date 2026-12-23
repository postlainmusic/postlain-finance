package com.postlain.finance

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postlain.finance.ui.theme.*
import org.json.JSONObject

@Composable
fun NotificationsScreen(
    data: JSONObject,
    state: JSONObject,
    onApproveHint: (JSONObject) -> Unit,
    onDismissHint: (String) -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalGlassPalette.current
    var filter by remember { mutableIntStateOf(0) } // 0: Tất cả, 1: Ngân hàng, 2: Gợi ý
    val hints = state.optJSONArray("hints").rows()
    val insights = data.optJSONArray("insights").rows().ifEmpty { data.optJSONArray("advice").rows() }

    Form {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                AuraEyebrow("TRUNG TÂM THÔNG BÁO")
                Heading("Thông báo & Ngân hàng")
            }
            TextButton(onClick = onOpenReminders) {
                Text("Giờ nhắc", color = p.accent, fontWeight = FontWeight.Bold)
            }
        }

        GlassSegmentedBar(
            items = listOf("Tất cả (${hints.size + insights.size})", "Ngân hàng (${hints.size})", "Thông minh (${insights.size})"),
            selectedIndex = filter,
            onSelect = { filter = it }
        )

        // Real Bank Notifications (from Android BankListener)
        if (filter == 0 || filter == 1) {
            if (hints.isEmpty() && filter == 1) {
                AuraEmpty(
                    title = "Chưa có biến động ngân hàng mới",
                    detail = "Khi ngân hàng hoặc ví gửi thông báo giao dịch thật, app sẽ tự bắt số tiền và hiện ở đây để bạn duyệt 1 chạm.",
                    action = "Cài đặt liên kết 14 ngân hàng",
                    onAction = onOpenSettings
                )
            } else {
                hints.forEach { h ->
                    val acc = h.optString("account", "Ngân hàng")
                    val kind = h.optString("kind", "expense")
                    val value = h.optLong("value")
                    val paired = h.optBoolean("pairedTransfer", false)
                    val toAcc = h.optString("to")
                    val key = h.optString("key")
                    GlassCard(radius = 20.dp, accentGlow = if (paired) p.accent else p.emerald) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DuotoneIcon(
                                icon = if (paired) Icons.Rounded.SwapHoriz else Icons.Rounded.AccountBalance,
                                tint = if (paired) p.accent else p.emerald
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    if (paired) "Chuyển khoản nội bộ · $acc → $toAcc" else "$acc · ${if (kind == "income") "+" else "−"}${cash(value)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = p.ink
                                )
                                Text(
                                    if (paired) "Phát hiện cặp biến động khớp ${cash(value)} trong vòng 5 phút. Gộp thành 1 lệnh Chuyển ví để không bị tính nhầm chi tiêu."
                                    else "Đọc tự động từ thông báo đẩy Android. Chạm để kiểm tra và lưu vào sổ.",
                                    fontSize = 12.5.sp,
                                    color = p.inkMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                    Button(
                                        onClick = { onApproveHint(h) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(if (paired) "Gộp chuyển ví" else "Duyệt ghi sổ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = { onDismissHint(key) }) {
                                        Text("Bỏ qua", fontSize = 12.sp, color = p.inkMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smart Alerts & Insights
        if (filter == 0 || filter == 2) {
            if (insights.isEmpty() && filter == 2) {
                AuraEmpty(
                    title = "Mọi thứ đều ổn định",
                    detail = "Chưa có cảnh báo vượt nhịp chi tiêu hay việc gấp nào cần xử lý ngay."
                )
            } else {
                insights.forEach { a ->
                    val prio = a.optInt("priority", 1)
                    val tint = when {
                        prio >= 3 -> p.coral
                        prio == 2 -> p.gold
                        else -> p.accent
                    }
                    GlassCard(radius = 20.dp, accentGlow = if (prio >= 2) tint else null) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DuotoneIcon(
                                icon = if (prio >= 2) Icons.Rounded.NotificationsActive else Icons.Rounded.AutoAwesome,
                                tint = tint
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(a.optString("title", "Gợi ý thông minh"), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink)
                                val detail = a.optString("detail", a.optString("body"))
                                if (detail.isNotEmpty()) {
                                    Text(detail, fontSize = 12.5.sp, color = p.inkMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
