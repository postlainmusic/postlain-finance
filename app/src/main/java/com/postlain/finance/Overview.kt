package com.postlain.finance

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.focus.*
import java.time.LocalDate
import org.json.*
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import java.time.temporal.ChronoUnit
import androidx.compose.ui.draw.clip

@Composable fun Caption(s:String)=Text(s.uppercase(),letterSpacing=0.8.sp,fontWeight=FontWeight.SemiBold,fontSize=11.sp,color=com.postlain.finance.ui.theme.LocalGlassPalette.current.inkSubtle)
@Composable fun Home(data:JSONObject,state:JSONObject,go:(Int)->Unit,entry:(JSONObject)->Unit,dismiss:(String)->Unit){
    val pal = com.postlain.finance.ui.theme.LocalGlassPalette.current
    val r=data.latest()
    val ctx=LocalContext.current
    val p=ctx.getSharedPreferences("display",0)
    var hide by remember{mutableStateOf(p.getBoolean("hide",false))}
    var whatIf by remember{mutableFloatStateOf(0f)}
    fun amount(n:Long)=if(hide)"••••••" else cash(n)
    val hints=state.optJSONArray("hints").rows()
    val held=((r?.optLong("balance")?:0L)-(r?.optLong("free")?:0L)).coerceAtLeast(0)
    Form {
        // Open-canvas financial hero — number leads, zero box chrome
        Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Khả dụng sau dự trù", fontSize = 13.sp, color = pal.inkMuted, modifier = Modifier.weight(1f))
                IconButton(onClick = { hide = !hide; p.edit().putBoolean("hide", hide).apply() }, modifier = Modifier.size(32.dp)) {
                    Icon(if (hide) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Ẩn số tiền", tint = pal.inkMuted, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                amount(r?.optLong("free") ?: data.optLong("opening")),
                fontSize = 36.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.1).sp,
                color = pal.ink,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
            if (r != null) {
                Text(
                    "An toàn hôm nay ${amount(r.optLong("safeToday"))} · Còn ${r.optInt("remaining")} ngày",
                    fontSize = 13.sp,
                    color = pal.inkMuted
                )
            }
        }

        // Flat action bar separated by hairlines
        HorizontalDivider(thickness = 0.5.dp, color = pal.divider)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple("Chi", Icons.Rounded.NorthEast, pal.coral),
                Triple("Thu", Icons.Rounded.SouthWest, pal.emerald),
                Triple("Chuyển", Icons.Rounded.SwapHoriz, pal.accent)
            ).forEachIndexed { i, (label, icon, tint) ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.surface1)
                        .clickable { entry(json("kind" to kinds[i])) }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = pal.ink)
                }
            }
        }

        if (r != null && !hide) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AuraSection("Dòng tiền kỳ này", "Báo cáo") { go(7) }
                Row(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(pal.surface2)) {
                    listOf(r.optLong("free") to pal.accent, held to pal.titanium, r.optLong("spent") to pal.coral).forEach { (n, color) ->
                        if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(color))
                    }
                }
                Line("Đã dành riêng", amount(held))
                Line("Đã chi", amount(r.optLong("spent")))
            }

            HorizontalDivider(thickness = 0.5.dp, color = pal.divider)

            // Quiet inline What-If simulator (no check/warning glyphs)
            val freeAfter = r.optLong("free") - whatIf.toLong()
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Ước tính chi thêm", Modifier.weight(1f), fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = pal.ink)
                    Text(
                        cash(whatIf.toLong()),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (freeAfter >= 0) pal.ink else pal.coral,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
                Slider(
                    value = whatIf,
                    onValueChange = { whatIf = it },
                    valueRange = 0f..5_000_000f,
                    steps = 49,
                    colors = SliderDefaults.colors(
                        thumbColor = pal.ink,
                        activeTrackColor = if (freeAfter >= 0) pal.accent else pal.coral,
                        inactiveTrackColor = pal.surface3
                    )
                )
                if (whatIf > 0f) {
                    Text(
                        if (freeAfter >= 0) "Còn lại ${cash(freeAfter)} khả dụng sau khoản này."
                        else "Vượt hạn mức ${cash(-freeAfter)}.",
                        fontSize = 12.5.sp,
                        color = if (freeAfter >= 0) pal.inkMuted else pal.coral
                    )
                }
            }
        }

        if (data.optString("stage") != "ACTIVE" || r?.optInt("remaining") == 0) {
            HorizontalDivider(thickness = 0.5.dp, color = pal.divider)
            Row(
                Modifier.fillMaxWidth().clickable { go(3) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (data.getJSONObject("pending").length() == 2) "Phân bổ đang chờ duyệt" else "Bắt đầu kỳ lương mới", fontWeight = FontWeight.SemiBold, color = pal.ink)
                    Text("Chốt kế hoạch cho chu kỳ tiếp theo.", fontSize = 12.5.sp, color = pal.inkMuted)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = pal.inkSubtle, modifier = Modifier.size(18.dp))
            }
        }

        if (hints.isNotEmpty()) {
            AuraSection("Chờ đối chiếu", "Xem hết") { go(34) }
            hints.asReversed().take(3).forEachIndexed { idx, a ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.optString("account") + " · " + a.money("value"), Modifier.weight(1f), color = pal.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    TextButton(onClick = { entry(a) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Duyệt", color = pal.accent) }
                    TextButton(onClick = { dismiss(a.optString("key")) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Bỏ", color = pal.inkMuted) }
                }
                if (idx < hints.take(3).lastIndex) HorizontalDivider(thickness = 0.5.dp, color = pal.divider)
            }
        }

        AuraSection("Gần đây", "Sổ tiền") { go(1) }
        val rows = lanes.indices.flatMap { l -> data.list(l, "rows").map { l to it } }.reversed().sortedByDescending { it.second.optString("date") }
        if (rows.isEmpty()) AuraEmpty("Chưa có giao dịch", "Chạm nút + để ghi khoản đầu tiên.")
        else Column {
            rows.take(6).forEachIndexed { idx, (l, t) ->
                Movement(t, l) { go(1) }
                if (idx < rows.take(6).lastIndex) HorizontalDivider(thickness = 0.5.dp, color = pal.divider)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Cập nhật ${data.optString("today")} · ${role(data.getString("by"))}", fontSize = 11.5.sp, color = pal.inkSubtle)
    }
}
@Composable fun Movement(t:JSONObject,l:Int,click:()->Unit){
    val pal = com.postlain.finance.ui.theme.LocalGlassPalette.current
    val kind=t.optString("kind")
    val tint = when(kind){"income"->pal.emerald;"transfer"->pal.accent;else->pal.inkMuted}
    Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(
            imageVector = when(kind){"income"->Icons.Rounded.SouthWest;"transfer"->Icons.Rounded.SwapHoriz;else->Icons.Rounded.NorthEast},
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)){
            Text(t.optString("category"),fontWeight=FontWeight.Medium,fontSize=14.sp,color=pal.ink)
            Text(t.optString("date").takeLast(5)+" · "+(if(l==0)"Chung" else "Riêng")+" · "+t.optString("account")+
                (if(kind=="transfer")" → "+t.optString("to") else ""),fontSize=12.sp,color=pal.inkSubtle)
            if(t.optString("note").isNotBlank())Text(t.optString("note"),fontSize=12.5.sp,color=pal.inkMuted)
        }
        Text(
            (when(kind){"income"->"+";"expense"->"−";else->"↔ "})+t.money("value"),
            color=if(kind=="income")pal.emerald else pal.ink,
            fontWeight=FontWeight.SemiBold,
            fontSize=14.sp,
            style=LocalTextStyle.current.copy(fontFeatureSettings="tnum")
        )
    }
}
@Composable fun Ledger(data:JSONObject,queue:List<JSONObject>,busy:Boolean,send:(JSONObject)->Unit,entry:(JSONObject)->Unit){
    var filter by remember{mutableIntStateOf(0)}
    var query by remember{mutableStateOf("")}
    var kind by remember{mutableIntStateOf(0)}
    var selected by remember{mutableStateOf<Pair<Int,JSONObject>?>(null)}
    val trash=filter==3
    val rows=lanes.indices.flatMap{l->data.list(l,if(trash)"trash" else "rows").map{l to it}}.filter{(l,t)->
        (filter==0||trash||filter==l+1) && (kind==0||t.optString("kind")==kinds[kind-1]) &&
        listOf("note","date","category","value","account","to").any{t.optString(it).contains(query.trim(),true) || role(t.optString("by")).contains(query.trim(),true)}
    }.reversed().sortedByDescending{it.second.optString("date")}
    Column {
        Heading("Sổ tiền")
        Field("Tìm tên, ví, ngày hoặc số tiền",query){query=it}
        Choices(listOf("Tất cả","Chung","Riêng","Đã xóa"),filter){filter=it}
        Choices(listOf("Mọi loại","Chi","Thu","Chuyển"),kind){kind=it}
        LazyColumn {
            items(queue){Line("Đợi gửi · "+it.optString("category"),it.money("value"))}
            if(rows.isEmpty())item{Text("Chưa có giao dịch phù hợp.")}
            items(rows){pair->Movement(pair.second,pair.first){selected=pair};HorizontalDivider()}
        }
    }
    selected?.let { (l,t)->
        val mine=t.optString("by")==data.optString("by")
        AlertDialog(onDismissRequest={selected=null},title={Text(t.optString("category")+" · "+t.money("value"))},text={
            Column{
                Text(t.optString("date")+" · "+role(t.optString("by")))
                if(!trash){
                    TextButton(onClick={entry(JSONObject(t.toString()).put("scope",lanes[l]).put("date",today()))}){Text("Ghi lại hôm nay")}
                    if(mine)TextButton(onClick={entry(JSONObject(t.toString()).put("scope",lanes[l]).put("edit",true))}){Text("Sửa giao dịch")}
                    TextButton(onClick={send(json("op" to "record","kind" to "favorite","name" to t.getString("category"),"value" to t.getLong("value"),"scope" to lanes[l]));selected=null},enabled=!busy){Text("Ghim làm khoản chi nhanh")}
                }
            }
        },confirmButton={if(mine)TextButton(enabled=!busy,onClick={
            send(json("op" to if(trash)"restore" else "delete","id" to t.getString("id"),"scope" to lanes[l]));selected=null
        }){Text(if(trash)"Khôi phục" else "Đưa vào thùng rác",color=rust)}},
            dismissButton={TextButton(onClick={selected=null}){Text("Đóng")}})
    }
}

