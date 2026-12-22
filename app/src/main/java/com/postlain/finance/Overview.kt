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
    val c=data.optJSONArray("cycles").rows().lastOrNull()
    val ctx=LocalContext.current
    val p=ctx.getSharedPreferences("display",0)
    var hide by remember{mutableStateOf(p.getBoolean("hide",false))}
    val blue=MaterialTheme.colorScheme.primary
    fun amount(n:Long)=if(hide)"••••" else cash(n)
    val hints=state.optJSONArray("hints").rows()
    Form {
        var page by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
        val labels=listOf("Khả dụng","Quỹ chung","Ví riêng")
        val sums=listOf(r?.optLong("free")?:data.optLong("opening"),r?.optLong("balance")?:data.optLong("opening"),data.getJSONObject("personal").optLong("balance"))
        Surface(color=Color(0xFF103BC4),contentColor=Color.White,shape=RoundedCornerShape(22.dp)){
            Box(Modifier.fillMaxWidth()){
                Canvas(Modifier.matchParentSize()){
                    repeat(18){i->drawCircle(Color.White.copy(alpha=.11f),size.width*(.23f+i*.014f),androidx.compose.ui.geometry.Offset(size.width*1.09f,size.height*.96f),style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))}
                }
                Column(Modifier.padding(17.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        labels.forEachIndexed{i,n->Text(n,Modifier.clickable{page=i}.padding(vertical=12.dp,horizontal=5.dp),fontSize=13.sp,color=Color.White.copy(alpha=if(page==i)1f else .72f),fontWeight=if(page==i)FontWeight.Bold else FontWeight.Normal)}
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick={hide=!hide;p.edit().putBoolean("hide",hide).apply()}){Icon(if(hide)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Ẩn hoặc hiện số dư")}
                    }
                    Text(amount(sums[page]),fontSize=if(amount(sums[page]).length>14)24.sp else 33.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color=Color.White.copy(alpha=.22f))
                    Spacer(Modifier.height(12.dp))
                    if(page==2)Text("Chỉ hiển thị trên hồ sơ của bạn",fontSize=13.sp)
                    else if(r!=null){
                        Text("Hôm nay có thể chi  ·  "+amount(r.optLong("safeToday")),fontWeight=FontWeight.SemiBold)
                        Text("Còn "+r.optInt("remaining")+" ngày   /   Kỳ tới "+c?.optString("next"),fontSize=12.sp)
                    }else Text("Chưa chốt kỳ lương",fontSize=13.sp)
                }
            }
        }
        Actions(go,entry)
        val open=familyRows(data).filterNot{it.optBoolean("done")}
        TextButton(onClick={go(18)},modifier=Modifier.fillMaxWidth()){Text("Gia đình   ·   "+open.count{it.optString("due","9999")<=today()}+" việc đến hạn   →")}
        if(r!=null && !hide){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Dòng tiền chung",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=19.sp)
                TextButton(onClick={go(7)}){Text("Báo cáo →")}
            }
            val held=(r.optLong("balance")-r.optLong("free")).coerceAtLeast(0)
            Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)){
                listOf(r.optLong("free") to blue,held to Color(0xFF89B7FB),r.optLong("spent") to Color(0xFFF68D62)).forEach{(n,color)->
                    if(n>0)Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(color))
                }
            }
            Line("Đã dành riêng",amount(held))
            Line("Đã chi",amount(r.optLong("spent")))
        }
        if(data.optString("stage")!="ACTIVE" || r?.optInt("remaining")==0){
            OutlinedButton(onClick={go(3)},modifier=Modifier.fillMaxWidth()){
                Text(if(data.getJSONObject("pending").length()==2)"Duyệt phân bổ" else "Nhập lương và bắt đầu kỳ")
            }
        }
        if(!hide){
            r?.optJSONArray("alerts").rows().take(2).forEach{a->
                Text(a.optString("message")+(if(a.optLong("impact")>0)"  "+a.money("impact") else ""),color=rust)
            }
            if(hints.isNotEmpty())Caption("Chờ đối chiếu")
            hints.asReversed().forEach{a->Row(verticalAlignment=Alignment.CenterVertically){
                Text(a.optString("account")+" · "+a.money("value"),Modifier.weight(1f))
                TextButton(onClick={entry(a)}){Text("Xem")}
                TextButton(onClick={dismiss(a.optString("key"))}){Text("Bỏ")}
            }}
            val records=lanes.indices.flatMap{l->data.list(l,"records").map{l to it}}
            records.filter{(_,v)->v.optString("kind")=="bill" && !v.optBoolean("done")}.forEach{(_,v)->
                Line(v.optString("name")+(if(v.isNull("due"))"" else " · "+v.optString("due")),v.money("value"))
            }
            val favs=records.filter{it.second.optString("kind")=="favorite"}
            if(favs.isNotEmpty()){
                Caption("Ghi lại")
                Row(Modifier.horizontalScroll(rememberScrollState())){
                    favs.forEach{(l,v)->TextButton(onClick={entry(json("category" to v.getString("name"),"scope" to lanes[l],"value" to v.getLong("value")))}){Text(v.optString("name")+" · "+v.money("value"))}}
                }
            }
            Caption("Gần đây")
            val rows=lanes.indices.flatMap{l->data.list(l,"rows").map{l to it}}.reversed().sortedByDescending{it.second.optString("date")}
            if(rows.isEmpty())Text("Chạm + để ghi khoản đầu tiên.")
            rows.take(5).forEach{(l,t)->Movement(t,l){go(1)}}
        }
        Text("Dữ liệu đến "+data.optString("today")+"   /   "+role(data.getString("by")),fontSize=12.sp)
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

