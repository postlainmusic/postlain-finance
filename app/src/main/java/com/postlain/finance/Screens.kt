package com.postlain.finance

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import org.json.*

fun validDay(d:String)=runCatching {LocalDate.parse(d);d.length==10 && d.startsWith("20") && d<=today()}.getOrDefault(false)
fun JSONObject.money(k:String)=cash(optLong(k))
@Composable fun Dashboard(data:JSONObject,go:(Int)->Unit){
    val r=data.optJSONArray("reports").rows().lastOrNull()
    val c=data.optJSONArray("cycles").rows().lastOrNull()
    Form {
        Heading("Sổ nhà mình")
        Surface(color=pine,shape=RoundedCornerShape(26.dp),modifier=Modifier.fillMaxWidth()){
            Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                Text("QUỸ CHUNG  ·  "+(c?.optString("start")?:"Chưa mở kỳ"),color=lime)
                Text(r?.money("balance")?:data.money("opening"),fontSize=30.sp,fontWeight=FontWeight.Bold,color=Color.White)
                if(r!=null) {
                    Text("Còn có thể chi hôm nay",color=Color.White)
                    Text(r.money("safeToday"),fontWeight=FontWeight.Bold,color=lime,fontSize=22.sp)
                    Text("Còn "+r.optInt("remaining")+" ngày  •  Dự kiến chốt "+c?.optString("next"),color=Color.White)
                }
            }
        }
        if(data.optString("stage")!="ACTIVE") Button(onClick={go(2)},modifier=Modifier.fillMaxWidth()){
            Text(if(data.optJSONObject("pending")?.length()==2)"Xem phương án chia tiền" else "Nhập lương kỳ mới")
        }
        Panel {
            Line("Tiền riêng của bạn",data.getJSONObject("personal").money("balance"))
            if(r!=null){
                Line("Thu nhập kỳ này",r.money("income"))
                Line("Đã chi chung",r.money("spent"))
                Line("Còn sau dự trù",r.money("free"))
                Line("Hạn mức 7 ngày",r.money("safeWeek"))
                Line("Dự kiến cuối kỳ",r.money("projected"))
                Line("Sức khỏe tài chính",r.getJSONObject("health").optInt("score").toString()+"/100")
            }
        }
        Button(onClick={go(1)},modifier=Modifier.fillMaxWidth()){Text("+  Ghi thu chi")}
        if(r!=null){
            r.optJSONArray("alerts").rows().forEach { a->Panel {
                Text(a.optString("message"),color=if(a.optString("level") in listOf("WARNING","CRITICAL")) rust else pine)
                if(a.optLong("impact")>0) Text(a.money("impact"),fontWeight=FontWeight.Bold)
            }}
            Panel {
                Text("Phân bổ kỳ này",fontWeight=FontWeight.Bold)
                r.optJSONArray("items").rows().forEach { i->
                    Line(i.optString("name"),i.money("funded"))
                    if(i.optString("type") in listOf("bill","budget","essential","debt"))
                        Text("Đã chi "+i.money("used"),fontSize=13.sp)
                }
            }
        }
        Text("Số liệu đồng bộ ngày "+data.optString("today")+" · Theo sổ nhập tay",fontSize=12.sp)
    }
}
@Composable fun Ledger(data:JSONObject,queue:List<JSONObject>,busy:Boolean,send:(JSONObject)->Unit){
    var lane by remember {mutableIntStateOf(0)}
    var kind by remember {mutableIntStateOf(0)}
    var value by remember {mutableStateOf("")}
    var category by remember {mutableStateOf("")}
    var note by remember {mutableStateOf("")}
    var day by remember {mutableStateOf(today())}
    var remove by remember {mutableStateOf<JSONObject?>(null)}
    val scope=if(lane==0)"shared" else "personal"
    val rows=data.getJSONObject(scope).optJSONArray("rows").rows().reversed().sortedByDescending {it.optString("date")}
    val categories=(data.optJSONArray("reports").rows().lastOrNull()?.optJSONArray("items").rows().map {it.optString("name")}+
        listOf("Ăn uống","Đi lại","Tiền nhà","Mua sắm","Thưởng","Khác")).distinct()
    LazyColumn(Modifier.fillMaxSize().imePadding(),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=40.dp)){
        item {
            Heading("Thu chi")
            Choices(listOf("Quỹ chung","Tiền riêng"),lane){lane=it}
            Choices(listOf("Chi","Thu ngoài lương"),kind){kind=it}
            Field("Số tiền (₫)",value,number=true){value=it}
            Choices(categories,categories.indexOf(category)){category=categories[it]}
            Field("Danh mục",category){category=it.take(60)}
            Field("Ngày · YYYY-MM-DD",day){day=it}
            Field("Ghi chú",note){note=it.take(240)}
            Button(enabled=!busy && validDay(day) && category.isNotBlank() && (value.toLongOrNull()?:0L) in 1L..1000000000000L,
                onClick={
                    send(json("op" to "put","scope" to scope,"kind" to if(kind==0)"expense" else "income",
                        "value" to value.toLong(),"category" to category.trim(),"date" to day,"note" to note.trim()))
                    value="";note=""
                },modifier=Modifier.fillMaxWidth()){Text("Ghi "+cash(value.toLongOrNull()?:0L))}
        }
        items(queue.filter{it.optString("scope")==scope}){t->Line("Chờ gửi · "+t.optString("category"),t.money("value"))}
        items(rows){t->Panel{
            Line(t.optString("category"),(if(t.optString("kind")=="expense")"−" else "+")+t.money("value"))
            Text(t.optString("date")+" · "+role(t.optString("by"))+"  "+t.optString("note"))
            if(t.optString("by")==data.optString("by")) TextButton(onClick={remove=t},enabled=!busy){Text("Xóa",color=rust)}
        }}
    }
    remove?.let { t->AlertDialog(onDismissRequest={remove=null},title={Text("Xóa khoản "+t.money("value")+"?")},
        confirmButton={TextButton(onClick={send(json("op" to "delete","scope" to scope,"id" to t.getString("id")));remove=null}){Text("Xóa")}},
        dismissButton={TextButton(onClick={remove=null}){Text("Hủy")}}) }
}
@Composable fun Allocation(data:JSONObject,busy:Boolean,send:(JSONObject)->Unit){
    val pending=data.getJSONObject("pending")
    val draft=data.optJSONObject("draft")
    val plan=draft?:data.optJSONObject("suggestion")
    var salary by remember {mutableStateOf("")}
    var day by remember {mutableStateOf(today())}
    var editing by remember(plan?.toString()) {mutableStateOf(false)}
    Form {
        Heading("Chia tiền")
        Panel {
            listOf("A","B").forEach {who->
                val x=pending.optJSONObject(who)
                Line(role(who),if(x==null)"Chưa nhập" else x.optString("date")+" · "+x.money("value"))
            }
        }
        Text("Kỳ bắt đầu vào ngày người sau cùng nhận lương. Hai người cùng duyệt để chốt.")
        Field("Lương của bạn · ₫",salary,number=true){salary=it}
        Field("Ngày nhận · YYYY-MM-DD",day){day=it}
        OutlinedButton(enabled=!busy && validDay(day) && (salary.toLongOrNull()?:-1L) in 0L..1000000000000L,onClick={
            send(json("op" to "salary","date" to day,"value" to salary.toLong()));salary=""
        }){ Text("Lưu lương của tôi") }
        if(plan!=null){
            Panel {
                Line("Tổng lương",plan.money("total"))
                Line("Quỹ chung",plan.money("shared"))
                plan.optJSONArray("items").rows().forEach {Line(it.optString("name"),it.money("funded"))}
                HorizontalDivider()
                listOf("A","B").forEach {who->
                    Line(role(who)+" góp",plan.getJSONObject("contribution").money(who))
                    Line("Còn riêng",plan.getJSONObject("personal").money(who))
                }
                if(plan.optLong("gap")>0) Text("Thiếu "+plan.money("gap")+" cho khoản bắt buộc",color=rust)
            }
            if(!editing){
                OutlinedButton(onClick={editing=true}){Text("Chỉnh khoản chi và cách chia")}
                if(draft==null) Button(enabled=!busy,onClick={send(json("op" to "plan"))}){Text("Dùng đề xuất này")}
                else {
                    val approved=draft.optJSONArray("approvals")
                    Text("Đã duyệt "+(approved?.length()?:0)+"/2")
                    if(!approved.toString().contains(data.optString("by"))) Button(enabled=!busy,onClick={
                        send(json("op" to "approve","acceptGap" to true))
                    }){Text(if(plan.optLong("gap")>0)"Chấp nhận thiếu hụt và duyệt" else "Tôi đồng ý")}
                }
            } else Editor(plan,busy,{editing=false},send)
        }
    }
}
@Composable fun Editor(plan:JSONObject,busy:Boolean,cancel:()->Unit,send:(JSONObject)->Unit){
    val lines=remember {mutableStateListOf<JSONObject>().apply {addAll(plan.optJSONArray("items").rows())}}
    var name by remember {mutableStateOf("")}
    var amount by remember {mutableStateOf("")}
    var type by remember {mutableIntStateOf(0)}
    var mode by remember {mutableIntStateOf(0)}
    var part by remember {mutableStateOf("")}
    val types=listOf("bill","essential","debt","reserve","goal","investment","budget")
    Panel {
        Text("Xóa rồi thêm lại để thay đổi số tiền.")
        lines.toList().forEach { row->
            TextButton(onClick={lines.remove(row)}){Text("−  "+row.optString("name")+" · "+row.money("value"))}
        }
        Choices(listOf("Hóa đơn","Thiết yếu","Nợ","Dự phòng","Mục tiêu","Tích lũy","Chi chung"),type){type=it}
        Field("Tên khoản",name){name=it.take(60)}
        Field("Số tiền",amount,number=true){amount=it}
        OutlinedButton(enabled=name.isNotBlank() && lines.none {it.optString("name")==name.trim()} && (amount.toLongOrNull()?:0L) in 1L..1000000000000L,onClick={
            lines.add(json("name" to name.trim(),"value" to amount.toLong(),"type" to types[type]));name="";amount=""
        }){Text("Thêm khoản")}
        Choices(listOf("Theo lương","Chia đều","Cố định","Tỷ lệ"),mode){mode=it;part=""}
        if(mode>=2) Field(if(mode==2)"Chồng góp · ₫" else "Chồng góp · %",part,number=true){part=it}
        Button(enabled=!busy && (mode<2 || (part.toLongOrNull()?:-1L) in 0L..(if(mode==2)1000000000000L else 100L)),onClick={
            val b=json("op" to "plan","items" to JSONArray(lines.toList()),"mode" to listOf("income","equal","fixed","custom")[mode])
            if(mode==2)b.put("a",part.toLong())
            if(mode==3)b.put("bps",part.toInt()*100)
            send(b);cancel()
        }){Text("Gửi cả hai cùng duyệt")}
        TextButton(onClick=cancel){Text("Hủy")}
    }
}
