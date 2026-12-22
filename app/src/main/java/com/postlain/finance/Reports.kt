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

import android.provider.CalendarContract
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

@Composable fun Assets(data:JSONObject,busy:Boolean,send:(JSONObject)->Unit,entry:(JSONObject)->Unit,initial:Int=0){
    var lane by remember{mutableIntStateOf(0)}
    var type by remember(initial){mutableIntStateOf(initial)}
    var name by remember{mutableStateOf("")}
    var amount by remember{mutableStateOf("")}
    var saved by remember{mutableStateOf("")}
    var date by remember{mutableStateOf("")}
    var edit by remember{mutableStateOf("")}
    val ctx=LocalContext.current
    val records=data.list(lane,"records")
    val movements=data.getJSONObject(lanes[lane]).getJSONObject("accountMovements")
    val keys=listOf("wallet","asset","debt","goal","bill","advance","shopping","favorite")
    val labels=listOf("Ví","Tài sản","Nợ","Mục tiêu","Hóa đơn","Chi hộ","Mua sắm","Ghim nhanh")
    fun clear(){edit="";name="";amount="";saved="";date=""}
    fun write(b:JSONObject){send(b.put("scope",lanes[lane]))}
    Form {
        Heading("Ví và quỹ")
        Choices(listOf("Gia đình","Riêng tôi"),lane){lane=it;clear()}
        val wallets=records.filter{it.optString("kind")=="wallet"}
        val net=records.sumOf {v->when(v.optString("kind")){
            "wallet","asset"->v.optLong("value")
            "debt"-> -v.optLong("value")
            else->0L
        }}+movements.keys().asSequence().sumOf{movements.optLong(it)}
        Line("Giá trị ròng đã ghi",cash(net))
        Text("Gồm số dư đầu ví, biến động ví, tài sản trừ nợ. Lương đã chia chưa tự ghi vào ví.",fontSize=13.sp)
        for(k in movements.keys().asSequence().toList())if(wallets.none{it.optString("name")==k})Line(k+" · biến động",movements.money(k))
        HorizontalDivider()
        Choices(labels,type){type=it;clear()}
        Field(if(type==0)"Tên ví khớp tên khi ghi thu chi" else "Tên khoản",name){name=it.take(60)}
        Field(when(type){0->"Số dư ban đầu";2->"Dư nợ";3->"Mục tiêu";else->"Số tiền"},amount,number=true){amount=it}
        if(type==3)Field("Đã để dành",saved,number=true){saved=it}
        if(type in 2..5)Field("Hạn · YYYY-MM-DD (tùy chọn)",date){date=it}
        val valid=date.isEmpty() || runCatching {LocalDate.parse(date);date.startsWith("20") && date.length==10}.getOrDefault(false)
        val duplicate=type==0 && wallets.any{it.optString("name")==name.trim() && it.optString("id")!=edit}
        if(duplicate)Text("Ví đã có trong sổ.",color=rust)
        Row{
            Button(enabled=!busy && valid && !duplicate && name.isNotBlank() && (amount.toLongOrNull()?:if(type==6)0L else -1L) in 0L..1000000000000L && (saved.toLongOrNull()?:0L)<=1000000000000L,onClick={
                val b=json("op" to "record","kind" to keys[type],"name" to name.trim(),"value" to (amount.toLongOrNull()?:0L),"saved" to (saved.toLongOrNull()?:0L))
                if(edit.isNotEmpty())b.put("id",edit)
                if(date.isNotEmpty())b.put("due",date)
                write(b);clear()
            }){Text(if(edit.isEmpty())"Thêm" else "Lưu sửa đổi")}
            if(edit.isNotEmpty())TextButton(onClick={clear()}){Text("Hủy")}
        }
        records.sortedByDescending{it.optString("kind")==keys[type]}.forEach{v->
            val i=keys.indexOf(v.optString("kind"))
            val n=v.optString("name")
            if(i>=0)Panel{
                Caption(labels[i]+" · "+role(v.optString("by"))+if(v.optBoolean("done"))" · Xong" else "")
                Line(n,cash(v.optLong("value")+if(i==0)movements.optLong(n) else 0L))
                if(i==3){
                    LinearProgressIndicator(progress={(v.optLong("saved").toFloat()/v.optLong("value").coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                    Text("Đã góp "+v.money("saved"))
                }
                if(!v.isNull("due"))TextButton(onClick={
                    val d=LocalDate.parse(v.getString("due")).atTime(9,0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli()
                    runCatching {ctx.startActivity(Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
                        .putExtra(CalendarContract.Events.TITLE,n).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,d).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,d+1800000))}
                }){Text("Thêm vào lịch · "+v.optString("due"))}
                Row(Modifier.horizontalScroll(rememberScrollState())){
                    if(i==0 || i>=4)TextButton(onClick={entry(json("scope" to lanes[lane]).apply{if(i==0)put("account",n) else {put("category",n);put("value",v.optLong("value"))}})}){Text("Ghi chi")}
                    if(v.optString("by")==data.optString("by") || i==6){
                        if(i==4 && !v.isNull("due"))TextButton(enabled=!busy,onClick={write(JSONObject(v.toString()).put("op","record").put("done",false).put("due",LocalDate.parse(v.getString("due")).plusMonths(1).toString()))}){Text("Chuyển hạn sang tháng sau")}
                        if(i in 4..6)TextButton(enabled=!busy,onClick={write(JSONObject(v.toString()).put("op","record").put("done",!v.optBoolean("done")))}){Text(if(v.optBoolean("done"))"Mở lại" else "Xong")}
                        TextButton(onClick={type=i;edit=v.getString("id");name=n;amount=v.optString("value");saved=v.optString("saved");date=if(v.isNull("due"))"" else v.optString("due")}){Text("Sửa")}
                        TextButton(enabled=!busy,onClick={write(json("op" to "remove","id" to v.getString("id")));clear()}){Text("Xóa",color=rust)}
                    }
                }
            }
        }
    }
}
fun csvCell(v:String):String{
    val safe=if(v.trimStart().firstOrNull() in listOf('=','-','+','@'))"'"+v else v
    return "\""+safe.replace("\"","\"\"")+"\""
}
@Composable fun Reports(data:JSONObject){
    var lane by remember{mutableIntStateOf(0)}
    var period by remember{mutableIntStateOf(0)}
    var offset by remember{mutableIntStateOf(0)}
    var trial by remember{mutableStateOf("")}
    val ctx=LocalContext.current
    val d=LocalDate.parse(today())
    val cycles=data.optJSONArray("cycles").rows().reversed()
    val start=when(period){
        1->d.minusDays(offset.toLong())
        2->d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(offset.toLong())
        3->d.withDayOfMonth(1).minusMonths(offset.toLong())
        4->d.withDayOfMonth(1).minusMonths(((d.monthValue-1)%3+offset*3).toLong())
        5->d.withDayOfYear(1).minusYears(offset.toLong())
        else->cycles.getOrNull(offset)?.let{LocalDate.parse(it.getString("start"))}?:LocalDate.of(2000,1,1)
    }
    val end=when(period){
        1->start.plusDays(1);2->start.plusWeeks(1);3->start.plusMonths(1);4->start.plusMonths(3);5->start.plusYears(1)
        else->cycles.getOrNull(offset-1)?.let{LocalDate.parse(it.getString("start"))}?:d.plusDays(1)
    }
    val rows=data.list(lane,"rows").filter{it.optString("date")>=start.toString() && it.optString("date")<end.toString()}
    val expenses=rows.filter{it.optString("kind")=="expense"}
    val total=expenses.sumOf{it.optLong("value")}
    val extra=rows.filter{it.optString("kind")=="income"}.sumOf{it.optLong("value")}
    val groups=expenses.groupBy{it.optString("category")}.mapValues{e->e.value.sumOf{it.optLong("value")}}
    var status by remember{mutableStateOf("")}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        if(uri!=null)status=runCatching{
            checkNotNull(ctx.contentResolver.openOutputStream(uri)).bufferedWriter().use{out->
                out.write("\uFEFFNgày,Loại,Ví,Ví nhận,Danh mục,Số tiền,Người ghi,Ghi chú\n")
                for(t in rows)out.write(listOf("date","kind","account","to","category","value","by","note").joinToString(","){csvCell(if(t.isNull(it))"" else t.optString(it))}+"\n")
            }
            "Đã xuất "+rows.size+" giao dịch"
        }.getOrDefault("Không ghi được tệp")
    }
    Form{
        Heading("Báo cáo")
        Choices(listOf("Chung","Riêng"),lane){lane=it}
        Choices(listOf("Kỳ lương","Ngày","Tuần","Tháng","Quý","Năm"),period){period=it;offset=0}
        Row{
            TextButton(enabled=if(period==0)offset+1<cycles.size else start.year>2000,onClick={offset++}){Text("← Trước")}
            TextButton(enabled=offset>0,onClick={offset--}){Text("Sau →")}
        }
        Caption(if(period==0 && cycles.isEmpty())"Từ lúc bắt đầu" else start.toString()+"   —   "+minOf(end.minusDays(1),d))
        Text(cash(total),fontSize=32.sp,fontWeight=FontWeight.Bold)
        Line("Khoản chi",expenses.size.toString())
        Line("Thu ngoài lương",cash(extra))
        groups.toList().sortedByDescending{it.second}.forEach{(k,v)->
            Line(k,cash(v))
            LinearProgressIndicator(progress={v.toFloat()/total.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth().height(7.dp))
        }
        ExportFiles(rows,lanes[lane]+"-"+start)
        OutlinedButton(onClick={export.launch("Finance-"+lanes[lane]+"-"+start+".csv")}){Text("Xuất giao dịch CSV")}
        if(status.isNotEmpty())Text(status)
        if(lane==0 && period==0)data.optJSONArray("reports").rows().reversed().getOrNull(offset)?.let{r->
            Panel{
                Caption("Dòng tiền gia đình")
                Line("Thu nhập",r.money("income"))
                Line("Dòng tiền chung",r.money("cashFlow"))
                Line("Chi linh hoạt / ngày",r.money("flexibleBurnPerDay"))
                Line("Dự kiến cuối kỳ",r.money("projected"))
                Line("Điểm sức khỏe",r.getJSONObject("health").optInt("score").toString()+"/100")
                if(!r.isNull("runwayCycles"))Line("Dự phòng",r.optString("runwayCycles")+" kỳ")
                r.optJSONArray("items").rows().forEach{i->Line(i.optString("name"),i.money("used")+" / "+i.money("funded"))}
                r.optJSONArray("alerts").rows().forEach{a->Text(a.optString("message")+" "+if(a.optLong("impact")>0)a.money("impact") else "",color=rust)}
            }
            if(offset==0)Panel{
                Caption("Nếu mua ngay")
                Field("Giá dự kiến",trial,number=true){trial=it}
                val price=trial.toLongOrNull()?:0L
                val free=r.optLong("free")-price
                Line("Còn sau dự trù",cash(free))
                Line("Cuối kỳ dự kiến",cash(r.optLong("projected")-price))
                if(free<0)Text("Thiếu "+cash(-free)+" so với kế hoạch.",color=rust)
            }
        }
    }
}

