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
    val links=listOf("Giao dịch và tìm kiếm" to 1,"Lương và phân bổ ngân sách" to 3,"Báo cáo và xuất CSV" to 7,"Dự báo và mô phỏng mua sắm" to 8,
        "Ví và tài khoản" to 10,"Tài sản" to 11,"Công nợ" to 12,"Mục tiêu tiết kiệm" to 13,"Hóa đơn" to 14,"Chi hộ" to 15,"Danh sách mua sắm" to 16,"Giao dịch mẫu" to 17,"Cài đặt và cập nhật" to 6)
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
