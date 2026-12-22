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

@Composable fun Caption(s:String)=Text(s.uppercase(),letterSpacing=1.3.sp,fontWeight=FontWeight.Bold,fontSize=11.sp,color=pine.copy(alpha=.65f))
@Composable fun Home(data:JSONObject,state:JSONObject,go:(Int)->Unit,entry:(JSONObject)->Unit,dismiss:(String)->Unit){
    val r=data.latest()
    val ctx=LocalContext.current
    val p=ctx.getSharedPreferences("display",0)
    var hide by remember{mutableStateOf(p.getBoolean("hide",false))}
    fun amount(n:Long)=if(hide)"••••" else cash(n)
    val hints=state.optJSONArray("hints").rows()
    val held=((r?.optLong("balance")?:0L)-(r?.optLong("free")?:0L)).coerceAtLeast(0)
    Form {
        AuraEyebrow("Money")
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){Text("Tổng quan",style=MaterialTheme.typography.headlineLarge);Text(if(r==null)"Chưa chốt kỳ" else "Còn "+r.optInt("remaining")+" ngày trong kỳ",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)}
            IconButton(onClick={hide=!hide;p.edit().putBoolean("hide",hide).apply()}){Icon(if(hide)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Ẩn số tiền")}
        }
        Column(Modifier.fillMaxWidth().padding(vertical=12.dp)){
            AuraEyebrow("Khả dụng sau dự trù")
            Text(amount(r?.optLong("free")?:data.optLong("opening")),fontSize=42.sp,fontWeight=FontWeight.Medium,letterSpacing=(-1.5).sp)
            if(r!=null)Text("Hôm nay có thể chi "+amount(r.optLong("safeToday")),color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            listOf("Chi" to Icons.Rounded.NorthEast,"Thu" to Icons.Rounded.SouthWest,"Chuyển" to Icons.Rounded.SwapHoriz).forEachIndexed{i,(label,icon)->
                Surface(onClick={entry(json("kind" to kinds[i]))},shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.7f),modifier=Modifier.weight(1f)){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Icon(icon,label,Modifier.size(20.dp));Text(label,fontWeight=FontWeight.SemiBold)}
                }
            }
        }
        if(r!=null&&!hide){
            AuraSection("Dòng tiền","Báo cáo"){go(7)}
            Row(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)){
                listOf(r.optLong("free") to MaterialTheme.colorScheme.primary,held to MaterialTheme.colorScheme.secondary,r.optLong("spent") to MaterialTheme.colorScheme.error.copy(alpha=.7f)).forEach{(n,color)->if(n>0)Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(color))}
            }
            Line("Đã dành riêng",amount(held));Line("Đã chi",amount(r.optLong("spent")))
        }
        if(data.optString("stage")!="ACTIVE" || r?.optInt("remaining")==0){
            Surface(onClick={go(3)},shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.fillMaxWidth()){
                Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(if(data.getJSONObject("pending").length()==2)"Phân bổ đang chờ duyệt" else "Bắt đầu kỳ lương mới",fontWeight=FontWeight.SemiBold);Text("Giữ kế hoạch và tiền thực tế cùng một nhịp.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)};Icon(Icons.Rounded.ChevronRight,null)}
            }
        }
        val advice=data.optJSONArray("advice").rows().firstOrNull{it.optInt("priority")>0}
        if(advice!=null){AuraSection("Đáng chú ý");Column(Modifier.fillMaxWidth().padding(vertical=4.dp)){Text(advice.optString("title"),style=MaterialTheme.typography.titleLarge);if(!hide)Text(advice.optString("detail"),color=MaterialTheme.colorScheme.onSurfaceVariant)}}
        if(hints.isNotEmpty()){AuraSection("Chờ đối chiếu");hints.asReversed().take(3).forEach{a->Row(verticalAlignment=Alignment.CenterVertically){Text(a.optString("account")+" · "+a.money("value"),Modifier.weight(1f));TextButton(onClick={entry(a)}){Text("Xem")};TextButton(onClick={dismiss(a.optString("key"))}){Text("Bỏ")}}}}
        AuraSection("Gần đây","Tất cả"){go(1)}
        val rows=lanes.indices.flatMap{l->data.list(l,"rows").map{l to it}}.reversed().sortedByDescending{it.second.optString("date")}
        if(rows.isEmpty())AuraEmpty("Chưa có giao dịch","Chạm nút Tạo để ghi khoản đầu tiên.")
        rows.take(6).forEach{(l,t)->Movement(t,l){go(1)}}
        Text("Dữ liệu đến "+data.optString("today")+" · "+role(data.getString("by")),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun Movement(t:JSONObject,l:Int,click:()->Unit){
    val kind=t.optString("kind")
    Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(when(kind){"income"->Icons.Rounded.SouthWest;"transfer"->Icons.Rounded.SwapHoriz;else->Icons.Rounded.NorthEast},null,Modifier.size(38.dp).background(MaterialTheme.colorScheme.secondaryContainer,CircleShape).padding(9.dp),tint=MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)){
            Text(t.optString("category"),fontWeight=FontWeight.SemiBold)
            Text(t.optString("date").takeLast(5)+" · "+(if(l==0)"Chung" else "Riêng")+" · "+t.optString("account")+
                (if(kind=="transfer")" → "+t.optString("to") else ""),fontSize=12.sp,color=pine.copy(alpha=.66f))
            if(t.optString("note").isNotBlank())Text(t.optString("note"),fontSize=13.sp)
        }
        Text((when(kind){"income"->"+";"expense"->"−";else->"↔ "})+t.money("value"),color=if(kind=="income")MaterialTheme.colorScheme.primary else pine,fontWeight=FontWeight.Bold)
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

