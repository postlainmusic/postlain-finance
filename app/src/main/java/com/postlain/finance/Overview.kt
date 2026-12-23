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

@Composable fun Caption(s:String)=Text(s.uppercase(),letterSpacing=1.2.sp,fontWeight=FontWeight.Bold,fontSize=11.sp,color=com.postlain.finance.ui.theme.LocalGlassPalette.current.accent)
@Composable fun Home(data:JSONObject,state:JSONObject,go:(Int)->Unit,entry:(JSONObject)->Unit,dismiss:(String)->Unit){
    val pal = com.postlain.finance.ui.theme.LocalGlassPalette.current
    val r=data.latest()
    val ctx=LocalContext.current
    val p=ctx.getSharedPreferences("display",0)
    var hide by remember{mutableStateOf(p.getBoolean("hide",false))}
    var whatIf by remember{mutableFloatStateOf(500_000f)}
    fun amount(n:Long)=if(hide)"••••" else cash(n)
    val hints=state.optJSONArray("hints").rows()
    val held=((r?.optLong("balance")?:0L)-(r?.optLong("free")?:0L)).coerceAtLeast(0)
    Form {
        com.postlain.finance.ui.theme.MetallicHeroCard(radius = 24.dp) {
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("Khả dụng sau dự trù",fontSize=12.sp,color=Color(0xCCFFFFFF))
                    Text(amount(r?.optLong("free")?:data.optLong("opening")),fontSize=30.sp,fontWeight=FontWeight.Bold,letterSpacing=(-0.8).sp,color=Color.White)
                }
                IconButton(onClick={hide=!hide;p.edit().putBoolean("hide",hide).apply()}){
                    Icon(if(hide)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Ẩn số tiền",tint=Color.White)
                }
            }
            if(r!=null){
                Spacer(Modifier.height(6.dp))
                Text("Hôm nay có thể chi ${amount(r.optLong("safeToday"))} · Còn ${r.optInt("remaining")} ngày",fontSize=12.sp,color=Color(0xCCFFFFFF))
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            listOf(
                Triple("Ghi chi", Icons.Rounded.NorthEast, pal.coral),
                Triple("Ghi thu", Icons.Rounded.SouthWest, pal.emerald),
                Triple("Chuyển ví", Icons.Rounded.SwapHoriz, pal.accent)
            ).forEachIndexed{i,(label,icon,tint)->
                com.postlain.finance.ui.theme.GlassCard(
                    modifier=Modifier.weight(1f),
                    radius=18.dp,
                    onClick={entry(json("kind" to kinds[i]))},
                    contentPadding=PaddingValues(12.dp)
                ){
                    com.postlain.finance.ui.theme.DuotoneIcon(icon, tint, size=36.dp, iconSize=18.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(label,fontWeight=FontWeight.Bold,fontSize=13.sp,color=pal.ink)
                }
            }
        }
        if(r!=null&&!hide){
            com.postlain.finance.ui.theme.GlassCard(radius=20.dp){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("Dòng tiền kỳ này",Modifier.weight(1f),fontWeight=FontWeight.Bold,color=pal.ink)
                    TextButton(onClick={go(7)},contentPadding=PaddingValues(0.dp)){Text("Báo cáo ›",color=pal.accent,fontWeight=FontWeight.Bold)}
                }
                Row(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)){
                    listOf(r.optLong("free") to pal.accent, held to pal.accent2, r.optLong("spent") to pal.coral).forEach{(n,color)->if(n>0)Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(color))}
                }
                Spacer(Modifier.height(10.dp))
                Line("Đã dành riêng",amount(held));Line("Đã chi",amount(r.optLong("spent")))
            }
            // Interactive What-If purchase simulator
            val freeAfter = r.optLong("free") - whatIf.toLong()
            com.postlain.finance.ui.theme.GlassCard(radius=20.dp){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("Nếu mua ngay món này",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=13.5.sp,color=pal.ink)
                    Text(cash(whatIf.toLong()),fontWeight=FontWeight.Bold,color=if(freeAfter>=0)pal.emerald else pal.coral)
                }
                Slider(
                    value=whatIf,
                    onValueChange={whatIf=it},
                    valueRange=0f..5_000_000f,
                    steps=49,
                    colors=SliderDefaults.colors(thumbColor=pal.accent,activeTrackColor=pal.accent)
                )
                Text(
                    if(freeAfter>=0) "✓ An toàn: khả dụng sau khi mua vẫn còn ${cash(freeAfter)}"
                    else "⚠ Vượt khả dụng ${cash(-freeAfter)} — nên đợi kỳ lương tới",
                    fontSize=12.sp,
                    fontWeight=FontWeight.SemiBold,
                    color=if(freeAfter>=0)pal.emerald else pal.coral
                )
            }
        }
        if(data.optString("stage")!="ACTIVE" || r?.optInt("remaining")==0){
            com.postlain.finance.ui.theme.GlassCard(radius=18.dp,accentGlow=pal.accent,onClick={go(3)}){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text(if(data.getJSONObject("pending").length()==2)"Phân bổ đang chờ duyệt" else "Bắt đầu kỳ lương mới",fontWeight=FontWeight.Bold,color=pal.ink)
                        Text("Giữ kế hoạch và tiền thực tế cùng một nhịp.",fontSize=12.5.sp,color=pal.inkMuted)
                    }
                    Icon(Icons.Rounded.ChevronRight,null,tint=pal.inkSubtle)
                }
            }
        }
        if(hints.isNotEmpty()){
            AuraSection("Biến động ngân hàng","Tất cả"){go(34)}
            com.postlain.finance.ui.theme.GlassCard(radius=20.dp){
                hints.asReversed().take(3).forEach{a->
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(a.optString("account")+" · "+a.money("value"),Modifier.weight(1f),color=pal.ink,fontWeight=FontWeight.SemiBold)
                        TextButton(onClick={entry(a)}){Text("Duyệt",color=pal.accent,fontWeight=FontWeight.Bold)}
                        TextButton(onClick={dismiss(a.optString("key"))}){Text("Bỏ",color=pal.inkMuted)}
                    }
                }
            }
        }
        AuraSection("Giao dịch gần đây","Sổ & Lịch"){go(1)}
        val rows=lanes.indices.flatMap{l->data.list(l,"rows").map{l to it}}.reversed().sortedByDescending{it.second.optString("date")}
        if(rows.isEmpty())AuraEmpty("Chưa có giao dịch","Chạm nút (+) bên dưới để ghi khoản đầu tiên.")
        else com.postlain.finance.ui.theme.GlassCard(radius=20.dp,contentPadding=PaddingValues(horizontal=14.dp,vertical=6.dp)){
            rows.take(6).forEachIndexed{idx,(l,t)->
                Movement(t,l){go(1)}
                if(idx < rows.take(6).lastIndex) HorizontalDivider(color=pal.divider)
            }
        }
        Text("Dữ liệu đến "+data.optString("today")+" · "+role(data.getString("by")),fontSize=11.sp,color=pal.inkSubtle)
    }
}
@Composable fun Movement(t:JSONObject,l:Int,click:()->Unit){
    val pal = com.postlain.finance.ui.theme.LocalGlassPalette.current
    val kind=t.optString("kind")
    val tint = when(kind){"income"->pal.emerald;"transfer"->pal.accent;else->pal.coral}
    Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
        com.postlain.finance.ui.theme.DuotoneIcon(
            icon=when(kind){"income"->Icons.Rounded.SouthWest;"transfer"->Icons.Rounded.SwapHoriz;else->Icons.Rounded.NorthEast},
            tint=tint, size=38.dp, iconSize=18.dp, radius=12.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)){
            Text(t.optString("category"),fontWeight=FontWeight.Bold,color=pal.ink)
            Text(t.optString("date").takeLast(5)+" · "+(if(l==0)"Quỹ chung" else "Riêng")+" · "+t.optString("account")+
                (if(kind=="transfer")" → "+t.optString("to") else ""),fontSize=12.sp,color=pal.inkMuted)
            if(t.optString("note").isNotBlank())Text(t.optString("note"),fontSize=12.5.sp,color=pal.inkMuted)
        }
        Text((when(kind){"income"->"+";"expense"->"−";else->"↔ "})+t.money("value"),color=if(kind=="income")pal.emerald else pal.ink,fontWeight=FontWeight.Bold)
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

