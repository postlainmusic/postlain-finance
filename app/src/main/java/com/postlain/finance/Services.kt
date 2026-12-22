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

@Composable fun Actions(go:(Int)->Unit,entry:(JSONObject)->Unit){
    val labels=listOf("Ghi chi","Ghi thu","Chuyển ví","Quét ảnh","Lương","Hóa đơn","Mục tiêu","Tất cả")
    val icons=listOf(Icons.Rounded.NorthEast,Icons.Rounded.SouthWest,Icons.Rounded.SwapHoriz,Icons.Rounded.DocumentScanner,Icons.Rounded.Payments,Icons.Rounded.ReceiptLong,Icons.Rounded.Savings,Icons.Rounded.GridView)
    Column(Modifier.fillMaxWidth()){
        repeat(2){row->Row {
            repeat(4){col->
                val i=row*4+col
                Column(Modifier.weight(1f).clickable{
                    when(i){
                        in 0..2 -> entry(json("kind" to kinds[i]))
                        3 -> entry(json("scan" to true))
                        else -> go(listOf(3,14,13,4)[i-4])
                    }
                }.padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Icon(icons[i],null,Modifier.size(42.dp).background(MaterialTheme.colorScheme.surface,RoundedCornerShape(14.dp)).padding(9.dp),tint=MaterialTheme.colorScheme.primary)
                    Text(labels[i],fontSize=12.sp,fontWeight=FontWeight.Medium)
                }
            }
        }}
    }
}

@Composable fun Explore(data:JSONObject,go:(Int)->Unit,entry:(JSONObject)->Unit){
    var q by remember{mutableStateOf("")}
    val links=listOf("Gia đình · lịch chung và việc nhà" to 18,"Giao dịch và tìm kiếm" to 1,"Lương và phân bổ ngân sách" to 3,"Báo cáo và xuất CSV" to 7,"Dự báo và mô phỏng mua sắm" to 8,
        "Tính lãi kép, trả góp, chia đều, quy đổi" to 9,"Ví và tài khoản" to 10,"Tài sản" to 11,"Công nợ" to 12,"Mục tiêu tiết kiệm" to 13,"Hóa đơn" to 14,"Chi hộ" to 15,"Danh sách mua sắm" to 16,"Giao dịch mẫu" to 17,"Cài đặt và cập nhật" to 6)
    fun norm(s:String)=java.text.Normalizer.normalize(s.lowercase().replace('đ','d'),java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
    val matches=links.filter{norm(it.first).contains(norm(q.trim()))}
    Form{
        Heading("Khám phá")
        Field("Tìm dịch vụ",q){q=it}
        if(q.isBlank())Actions(go,entry)
        if(matches.isEmpty())Text("Không tìm thấy dịch vụ. Thử từ khác.")
        matches.forEach{(title,n)->
            Row(Modifier.fillMaxWidth().clickable{go(n)}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(when(n){7->Icons.Rounded.BarChart;8->Icons.Rounded.TrendingUp;6->Icons.Rounded.Settings;3->Icons.Rounded.Event;1->Icons.Rounded.Search;else->Icons.Rounded.AccountBalanceWallet},null,tint=MaterialTheme.colorScheme.primary)
                Text(title,Modifier.weight(1f).padding(horizontal=14.dp),fontWeight=FontWeight.Medium)
                Icon(Icons.Rounded.ChevronRight,null)
            }
        }
    }
}

@Composable fun Outlook(data:JSONObject){
    val report=data.latest()
    var horizon by remember{mutableIntStateOf(0)}
    var cost by remember{mutableStateOf("")}
    val days=listOf(7,30,90,180,365)
    val now=LocalDate.parse(data.getString("today"))
    val rows=data.list(0,"rows").filter{it.optString("kind")=="expense"}
    fun window(offset:Long)=rows.filter{it.optString("date") in now.minusDays(offset+6).toString()..now.minusDays(offset).toString()}.sumOf{it.optLong("value")}
    Form{
        Heading("Dự báo quỹ chung")
        Line("7 ngày qua",cash(window(0)))
        Line("7 ngày trước đó",cash(window(7)))
        Line("Chênh lệch",cash(window(0)-window(7)))
        if(report==null)Text("Chốt kỳ lương đầu tiên để bắt đầu mô phỏng.")
        else{
            val free=report.optLong("free")
            val daily=report.optLong("flexibleBurnPerDay")
            Field("Khoản định mua (đồng)",cost,number=true){cost=it}
            val left=free-(cost.toLongOrNull()?:0L)
            Line("Sau khi mua",cash(left))
            if(left<0)Text("Khoản này vượt tiền khả dụng.",color=rust)
            Choices(days.map{"$it ngày"},horizon){horizon=it}
            Text("Nếu chưa có thêm thu nhập",fontWeight=FontWeight.Bold)
            if(report.optInt("elapsed")<1 || daily<=0)Text("Chưa đủ dữ liệu chi linh hoạt để dự báo.")
            else{
                listOf("Chi tăng 20%" to 120L,"Giữ mức hiện tại" to 100L,"Chi giảm 20%" to 80L).forEach{(label,pct)->
                    Line(label,cash(left-daily*days[horizon]*pct/100))
                }
                Text("Mức chi linh hoạt hiện tại là "+cash(daily)+"/ngày. Mô phỏng trừ khoản định mua một lần, chưa tính hóa đơn mới ngoài dự trù hoặc lương tương lai.",fontSize=13.sp)
            }
            report.optJSONArray("alerts").rows().forEach{Text(it.optString("message"),color=rust)}
        }
    }
}

@Composable fun Calculator(){
    var mode by remember{mutableIntStateOf(0)}
    var principal by remember{mutableStateOf("")}
    var months by remember{mutableStateOf("12")}
    var rate by remember{mutableStateOf("6")}
    var deposit by remember{mutableStateOf("0")}
    Form{
        Heading("Công cụ tính")
        Choices(listOf("Lãi kép","Trả góp","Chia đều","Quy đổi"),mode){mode=it}
        Field("Số tiền",principal,number=true){principal=it}
        if(mode!=3)Field(if(mode==2)"Số người" else "Số tháng",months,number=true){months=it}
        if(mode!=2)Field(if(mode==3)"Tỷ giá tự nhập" else "Lãi suất năm (%)",rate){rate=it}
        if(mode==0)Field("Góp cuối mỗi tháng",deposit,number=true){deposit=it}
        val p=principal.toLongOrNull()?:0L
        val n=months.toIntOrNull()?:0
        val r=rate.replace(',','.').toDoubleOrNull()?:-1.0
        val m=r/1200
        if(p<=0 || (mode!=3 && n !in 1..600) || (mode!=2 && (!r.isFinite() || r<0 || r>(if(mode==3)1000000.0 else 100.0))) || mode==0 && deposit.isBlank())Text("Kiểm tra số tiền và thông số.")
        else Panel{
            val f=Math.pow(1+m,n.toDouble())
            when(mode){
                0->{
                    val d=deposit.toLong()
                    val x=p*f+d*(if(m==0.0)n.toDouble() else (f-1)/m)
                    if(x<9e18)Line("Ước tính cuối kỳ",cash(Math.round(x)))else Text("Số tiền quá lớn")
                    Text("Lãi cố định, ghép lãi hằng tháng, chưa tính thuế và phí.")
                }
                1->{
                    val x=if(m==0.0)p.toDouble()/n else p*m/(1-Math.pow(1+m,-n.toDouble()))
                    Line("Mỗi tháng",cash(Math.round(x)))
                    Line("Tổng lãi",cash(Math.round(x*n-p)))
                    Text("Mô hình trả đều với lãi suất cố định, chưa gồm phí.")
                }
                2->{Line("Mỗi người",cash(p/n));Line("Phần lẻ",cash(p%n))}
                else->Text("Kết quả  "+java.text.DecimalFormat("#,##0.####").format(p*r))
            }
        }
    }
}

fun familyRows(data:JSONObject)=data.list(0,"records").filter{it.optString("kind") in listOf("shopping","bill")}.sortedWith(compareBy<JSONObject>{it.optBoolean("done")}.thenBy{it.optString("due","9999")})
@Composable fun Family(data:JSONObject,busy:Boolean,send:(JSONObject)->Unit,go:(Int)->Unit,entry:(JSONObject)->Unit){
    var task by remember{mutableStateOf("")}
    var date by remember{mutableStateOf(today())}
    var time by remember{mutableStateOf("")}
    var owner by remember{mutableIntStateOf(0)}
    var type by remember{mutableIntStateOf(0)}
    val who=listOf("Cả hai","Chồng","Vợ")
    val kinds=listOf("Việc nhà","Lịch hẹn","Mua sắm")
    val rows=familyRows(data)
    val open=rows.filterNot{it.optBoolean("done")}
    val name=kinds[type]+" · "+who[owner]+" · "+time+" "+task.trim()
    val valid=runCatching{LocalDate.parse(date);if(time.isNotBlank())java.time.LocalTime.parse(time);true}.getOrDefault(false)
    Form{
        Heading("Nhà mình")
        val overdue=open.count{!it.isNull("due") && it.optString("due")<today()}
        if(overdue>0)Text("$overdue việc quá hạn",color=rust)
        val bills=open.filter{it.optString("kind")=="bill" && !it.isNull("due") && it.optString("due")<=LocalDate.parse(today()).plusDays(7).toString()}
        if(bills.isNotEmpty())Line("Hóa đơn đến hạn trong 7 ngày hoặc đã trễ",cash(bills.sumOf{it.optLong("value")}))
        open.filter{it.optString("name").startsWith("Lịch hẹn ·")}.groupBy{it.optString("due")+" "+it.optString("name").substringAfterLast(" · ").substringBefore(" ")}.forEach{(slot,events)->
            if(events.size>1 && ':' in slot)Text("Có lịch trùng giờ · "+slot,color=rust)
        }
        Choices(kinds,type){type=it}
        Field("Nội dung",task){task=it.take(36)}
        Choices(who,owner){owner=it}
        Field("Ngày · YYYY-MM-DD",date){date=it}
        Field("Giờ · HH:mm (tùy chọn)",time){time=it.take(5)}
        Button(enabled=!busy && valid && date.length==10 && date.startsWith("20") && task.isNotBlank() && name.length<=60,onClick={
            send(json("op" to "record","kind" to "shopping","name" to name,"due" to date,"value" to 0));task=""
        }){Text("Thêm vào lịch chung")}
        TextButton(onClick={go(14)}){Text("Quản lý hóa đơn")}
        rows.forEach{v->
            val bill=v.optString("kind")=="bill"
            Row(verticalAlignment=Alignment.CenterVertically){
                if(!bill)Checkbox(checked=v.optBoolean("done"),enabled=!busy,onCheckedChange={send(JSONObject(v.toString()).put("op","record").put("done",it))})
                Column(Modifier.weight(1f)){
                    Text(v.optString("name"),fontWeight=FontWeight.Medium)
                    Text((if(v.isNull("due"))"Chưa đặt ngày" else v.optString("due"))+if(v.optBoolean("done"))" · Xong" else "",fontSize=12.sp)
                }
                if(bill)TextButton(onClick={go(14)}){Text(v.money("value"))}
                else if(v.optString("name").startsWith("Mua sắm"))TextButton(onClick={entry(json("scope" to "shared","category" to "Mua sắm","note" to v.optString("name")))}){Text("Ghi chi")}
            }
        }
    }
}
