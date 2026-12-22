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
    var a by remember {mutableStateOf("")}
    var bDue by remember {mutableStateOf("")}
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
        Choices(listOf("Theo lương","Chia đều","Cố định","Tỷ lệ","Giữ riêng đều","Gộp hết","Theo nghĩa vụ"),mode){mode=it;part=""}
        if(mode==6){
            Field("Nghĩa vụ riêng chồng",a,number=true){a=it}
            Field("Nghĩa vụ riêng vợ",bDue,number=true){bDue=it}
        }
        if(mode in 2..3) Field(if(mode==2)"Chồng góp · ₫" else "Chồng góp · %",part,number=true){part=it}
        Button(enabled=!busy && (mode !in 2..3 || (part.toLongOrNull()?:-1L) in 0L..(if(mode==2)1000000000000L else 100L)),onClick={
            val b=json("op" to "plan","items" to JSONArray(lines.toList()),"mode" to listOf("income","equal","fixed","custom","same","pool","adaptive")[mode])
            if(mode==6)b.put("obligationA",a.toLongOrNull()?:0L).put("obligationB",bDue.toLongOrNull()?:0L)
            if(mode==2)b.put("a",part.toLong())
            if(mode==3)b.put("bps",part.toInt()*100)
            send(b);cancel()
        }){Text("Gửi cả hai cùng duyệt")}
        TextButton(onClick=cancel){Text("Hủy")}
    }
}
