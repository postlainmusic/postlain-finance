package com.postlain.finance

import androidx.compose.foundation.clickable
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
    var filter by remember { mutableIntStateOf(0) }
    val hints = state.optJSONArray("hints").rows()
    val insights = data.optJSONArray("insights").rows().ifEmpty { data.optJSONArray("advice").rows() }

    Form {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Heading("Thông báo")
            Spacer(Modifier.weight(1f))
            Text(
                "Giờ nhắc",
                color = p.accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onOpenReminders).padding(4.dp)
            )
        }

        GlassSegmentedBar(
            items = listOf("Tất cả (${hints.size + insights.size})", "Ngân hàng (${hints.size})", "Lưu ý (${insights.size})"),
            selectedIndex = filter,
            onSelect = { filter = it }
        )
        HorizontalDivider(thickness = 0.5.dp, color = p.divider)

        if (filter == 0 || filter == 1) {
            if (hints.isEmpty() && filter == 1) {
                AuraEmpty(
                    title = "Chưa có biến động ngân hàng",
                    detail = "Khi ngân hàng hoặc ví gửi thông báo giao dịch thật, app sẽ tự đọc số tiền để bạn duyệt.",
                    action = "Cài đặt liên kết ngân hàng",
                    onAction = onOpenSettings
                )
            } else {
                hints.forEachIndexed { idx, h ->
                    val acc = h.optString("account", "Ngân hàng")
                    val kind = h.optString("kind", "expense")
                    val value = h.optLong("value")
                    val paired = h.optBoolean("pairedTransfer", false)
                    val toAcc = h.optString("to")
                    val key = h.optString("key")
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (paired) "$acc → $toAcc · ${cash(value)}" else "$acc · ${if (kind == "income") "+" else "−"}${cash(value)}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = p.ink
                        )
                        Text(
                            if (paired) "Phát hiện cặp biến động khớp trong 5 phút. Có thể gộp thành lệnh chuyển ví."
                            else "Đọc từ thông báo giao dịch trên máy.",
                            fontSize = 13.sp,
                            color = p.inkMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Button(
                                onClick = { onApproveHint(h) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(if (paired) "Gộp chuyển ví" else "Ghi sổ", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { onDismissHint(key) }) {
                                Text("Bỏ qua", fontSize = 12.5.sp, color = p.inkMuted)
                            }
                        }
                    }
                    if (idx < hints.lastIndex || (filter == 0 && insights.isNotEmpty())) {
                        HorizontalDivider(thickness = 0.5.dp, color = p.divider)
                    }
                }
            }
        }

        if (filter == 0 || filter == 2) {
            if (insights.isEmpty() && filter == 2) {
                AuraEmpty("Chưa có lưu ý mới", "Nhịp chi tiêu và lịch trình hiện đang ổn định.")
            } else {
                insights.forEachIndexed { idx, a ->
                    val prio = a.optInt("priority", 1)
                    val tint = when { prio >= 3 -> p.coral; prio == 2 -> p.gold; else -> p.inkMuted }
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.NotificationsNone, null, tint = tint, modifier = Modifier.padding(top = 2.dp).size(18.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(a.optString("title", "Lưu ý"), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                            val detail = a.optString("detail", a.optString("body"))
                            if (detail.isNotEmpty()) Text(detail, fontSize = 13.sp, color = p.inkMuted)
                        }
                    }
                    if (idx < insights.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = p.divider)
                }
            }
        }
    }
}
