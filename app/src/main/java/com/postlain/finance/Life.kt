package com.postlain.finance

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LifeSpace(val tab:Int,val key:String,val title:String,val icon:ImageVector,val sub:String)
val spaces=listOf(
    LifeSpace(19,"finance","Tài chính",Icons.Rounded.AccountBalanceWallet,"Ví, lương và ngân sách"),
    LifeSpace(20,"time","Lịch",Icons.Rounded.CalendarToday,"Lịch hẹn, ca làm"),
    LifeSpace(21,"household","Việc nhà",Icons.Rounded.CheckCircle,"Phân công, bảo trì"),
    LifeSpace(22,"health","Sức khỏe",Icons.Rounded.FavoriteBorder,"Thói quen, lịch khám"),
    LifeSpace(23,"career","Công việc",Icons.Rounded.WorkOutline,"Dự án, việc cần làm"),
    LifeSpace(24,"shopping","Mua sắm",Icons.Rounded.ShoppingBag,"Danh sách và dự chi"),
    LifeSpace(25,"relationship","Hai chúng ta",Icons.Rounded.People,"Kỷ niệm, thời gian chung"),
    LifeSpace(26,"goals","Mục tiêu",Icons.Rounded.Flag,"Kế hoạch và tiến độ"),
    LifeSpace(27,"vault","Tài liệu",Icons.Rounded.FolderOpen,"Giấy tờ, hạn, tệp"),
    LifeSpace(28,"lifestyle","Trải nghiệm",Icons.Rounded.Explore,"Bữa ăn, chuyến đi"),
    LifeSpace(29,"automation","Tự động hóa",Icons.Rounded.NotificationsActive,"Nhắc theo điều kiện"),
    LifeSpace(31,"knowledge","Ghi chú",Icons.Rounded.EditNote,"Ý tưởng, kiến thức")
)
data class LifeRow(val scope:String,val item:JSONObject)
fun lifeRows(data:JSONObject):List<LifeRow> = listOf("shared","personal").flatMap{scope->
    data.optJSONObject(scope)?.optJSONArray("records").rows().filter{it.optString("kind")=="life"}.map{LifeRow(scope,it)}
}
fun dueDay(v:JSONObject)=if(v.isNull("due"))"" else v.optString("due")
fun lifeTarget(domain:String)=spaces.firstOrNull{it.key==domain}?.tab?:20
fun myItem(v:JSONObject,by:String)=v.optString("assignee") in listOf("both","private",by)
@Composable fun SectionTitle(s:String,action:String="",go:()->Unit={}){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(s,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
        if(action.isNotEmpty())TextButton(onClick=go){Text(action)}
    }
}
@Composable fun Shortcut(s:String,icon:ImageVector,modifier:Modifier=Modifier,onClick:()->Unit){
    Column(modifier.clickable(onClick=onClick).padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Icon(icon,null,Modifier.size(34.dp).padding(5.dp),tint=MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(s,fontSize=12.sp,maxLines=1)
    }
}
@Composable fun TodaySpace(data:JSONObject,state:JSONObject,go:(Int)->Unit,entry:(JSONObject)->Unit){
    val r=data.latest()
    val now=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
    val hour=LocalTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).hour
    val by=data.optString("by")
    val agenda=lifeRows(data).filter{!it.item.optBoolean("done")&&dueDay(it.item).isNotBlank()&&dueDay(it.item)<=now.toString()&&myItem(it.item,by)}
        .sortedWith(compareBy<LifeRow>{dueDay(it.item)}.thenBy{it.item.optString("time")})
    val legacy=familyRows(data).filter{!it.optBoolean("done")&&dueDay(it).isNotBlank()&&dueDay(it)<=now.toString()}
    val ctx=LocalContext.current
    val pref=ctx.getSharedPreferences("display",0)
    var hide by remember{mutableStateOf(pref.getBoolean("hide",false))}
    Form {
        Spacer(Modifier.height(5.dp))
        Text(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale("vi","VN"))),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
        Text(when(hour){in 5..10->"Chào buổi sáng";in 11..17->"Hôm nay của mình";else->"Chào buổi tối"},fontSize=33.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1).sp)
        Text("Có "+(agenda.size+legacy.size)+" việc đến hạn",color=MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(color=MaterialTheme.colorScheme.onSurface,contentColor=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(28.dp)){
            Column(Modifier.fillMaxWidth().padding(20.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Có thể chi hôm nay",Modifier.weight(1f),color=MaterialTheme.colorScheme.surface.copy(alpha=.68f))
                    IconButton(onClick={hide=!hide;pref.edit().putBoolean("hide",hide).apply()}){Icon(if(hide)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Ẩn số tiền")}
                }
                AnimatedContent(targetState=if(hide)"••••" else if(r!=null)cash(r.optLong("safeToday")) else "Chưa chốt kỳ",label="balance"){v->
                    Text(v,fontSize=if(v.length>14)28.sp else 35.sp,fontWeight=FontWeight.Medium,letterSpacing=(-1).sp)
                }
                Text(if(r==null)"Nhập lương để bắt đầu" else if(hide)"Quỹ chung" else "Khả dụng sau dự trù · "+cash(r.optLong("free")),fontSize=12.sp,color=MaterialTheme.colorScheme.surface.copy(alpha=.68f))
                Spacer(Modifier.height(12.dp))
                TextButton(onClick={go(if(r==null)3 else 19)}){Text("Mở tài chính  →",color=MaterialTheme.colorScheme.surface)}
            }
        }
        Row{
            Shortcut("Ghi chi",Icons.Rounded.NorthEast,Modifier.weight(1f)){entry(json("kind" to "expense"))}
            Shortcut("Lịch",Icons.Rounded.CalendarToday,Modifier.weight(1f)){go(20)}
            Shortcut("Việc nhà",Icons.Rounded.CheckCircle,Modifier.weight(1f)){go(21)}
            Shortcut("Mua sắm",Icons.Rounded.ShoppingBag,Modifier.weight(1f)){go(24)}
        }
        if(data.optString("stage")!="ACTIVE")TextButton(onClick={go(3)}){Text("Nhận lương và chia tiền  →")}
        SectionTitle("Tiếp theo","Xem lịch"){go(20)}
        if(agenda.isEmpty()&&legacy.isEmpty())Text("Chưa có việc đến hạn.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        agenda.take(5).forEach{row->
            Row(Modifier.fillMaxWidth().clickable{go(lifeTarget(row.item.optString("domain")))}.padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
                Text(row.item.optString("time").ifBlank { dueDay(row.item).takeLast(5) },Modifier.width(57.dp),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)){Text(row.item.optString("name"),fontWeight=FontWeight.Medium);Text(if(row.scope=="shared")"Gia đình" else "Riêng tôi",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                Icon(Icons.Rounded.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
        }
        if(legacy.isNotEmpty())TextButton(onClick={go(18)}){Text("Còn "+legacy.size+" việc và hóa đơn từ sổ cũ")}
        val advice=data.optJSONArray("advice").rows().firstOrNull{it.optInt("priority")>0}
        if(advice!=null){
            SectionTitle("Đáng chú ý")
            Row(Modifier.fillMaxWidth().padding(vertical=8.dp)){
                Icon(Icons.Rounded.NotificationsNone,null,tint=MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column{Text(advice.optString("title"),fontWeight=FontWeight.Medium);if(!hide)Text(advice.optString("detail"),fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            }
        }
        if(state.optJSONArray("hints").rows().isNotEmpty())TextButton(onClick={go(19)}){Text("Đối chiếu "+state.optJSONArray("hints").rows().size+" thông báo ví")}
    }
}

@Composable fun UsSpace(data:JSONObject,go:(Int)->Unit){
    val shared=lifeRows(data).filter{it.scope=="shared"}
    val now=today()
    val relationship=shared.filter{it.item.optString("domain")=="relationship"}
    val goals=shared.filter{it.item.optString("domain")=="goals"}
    val upcoming=shared.filter{!it.item.optBoolean("done")&&dueDay(it.item).isNotBlank()&&dueDay(it.item)>=now}.sortedBy{dueDay(it.item)}.take(4)
    Form{
        AuraEyebrow("Us")
        Text("Chúng ta",style=MaterialTheme.typography.displayLarge)
        Text("Những thứ cần cùng nhau, ở cùng một chỗ.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Surface(onClick={go(25)},shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.weight(1f)){
                Column(Modifier.padding(16.dp)){AuraEyebrow("Kỷ niệm");Text(relationship.size.toString(),fontSize=34.sp,fontWeight=FontWeight.Medium);Text("khoảnh khắc & kế hoạch",fontSize=12.sp)}
            }
            Surface(onClick={go(26)},shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.weight(1f)){
                Column(Modifier.padding(16.dp)){AuraEyebrow("Mục tiêu");Text(goals.count{!it.item.optBoolean("done")}.toString(),fontSize=34.sp,fontWeight=FontWeight.Medium);Text("đang cùng theo đuổi",fontSize=12.sp)}
            }
        }
        AuraSection("Sắp tới")
        if(upcoming.isEmpty())AuraEmpty("Lịch chung đang thoáng","Thêm một kế hoạch, việc nhà hoặc buổi hẹn để hai người cùng thấy.","Thêm kế hoạch"){go(25)}
        upcoming.forEach{row->
            Row(Modifier.fillMaxWidth().clickable{go(lifeTarget(row.item.optString("domain")))}.padding(vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
                Text(dueDay(row.item).takeLast(5),Modifier.width(58.dp),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)){Text(row.item.optString("name"),fontWeight=FontWeight.Medium);Text(spaces.firstOrNull{it.key==row.item.optString("domain")}?.title?:"Chung",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.55f))
        }
        AuraSection("Không gian chung")
        listOf(25,26,21,20,24,28).mapNotNull{id->spaces.firstOrNull{it.tab==id}}.forEach{sp->
            Row(Modifier.fillMaxWidth().clickable{go(sp.tab)}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(sp.icon,null,Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(horizontal=14.dp)){Text(sp.title,fontWeight=FontWeight.SemiBold);Text(sp.sub,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable fun SpaceIndex(go:(Int)->Unit){
    var q by rememberSaveable{mutableStateOf("")}
    fun norm(s:String)=java.text.Normalizer.normalize(s.lowercase().replace('đ','d'),java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
    Form{
        AuraEyebrow("Life")
        Heading("Cuộc sống")
        Text("Mọi thứ ngoài tiền, được sắp theo đúng lúc cần dùng.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        Field("Tìm lịch, việc, mục tiêu, tài liệu…",q){q=it}
        val filtered=spaces.filter{norm(it.title+" "+it.sub).contains(norm(q))}
        filtered.forEach{sp->
            Row(Modifier.fillMaxWidth().clickable{go(sp.tab)}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
                Surface(shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.surface){Icon(sp.icon,null,Modifier.size(44.dp).padding(11.dp),tint=MaterialTheme.colorScheme.primary)}
                Column(Modifier.weight(1f).padding(horizontal=13.dp)){Text(sp.title,fontSize=17.sp,fontWeight=FontWeight.Medium);Text(sp.sub,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                Icon(Icons.Rounded.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val tools=listOf("Giao dịch" to 1,"Kỳ lương" to 3,"Ví và tài sản" to 5,"Báo cáo" to 7,"Dự báo" to 8,"Công cụ tính" to 9,"Ví" to 10,"Tài sản" to 11,"Công nợ" to 12,"Mục tiêu tiết kiệm" to 13,"Hóa đơn" to 14,"Chi hộ" to 15,"Danh sách mua sắm cũ" to 16,"Giao dịch mẫu" to 17,"Sổ gia đình trước đây" to 18).filter{norm(it.first).contains(norm(q))}
        if(tools.isNotEmpty())SectionTitle("Tiện ích tài chính")
        tools.forEach{(s,id)->Row(Modifier.fillMaxWidth().clickable{go(id)}.padding(vertical=12.dp)){Text(s,Modifier.weight(1f));Icon(Icons.Rounded.ChevronRight,null)}}
        if(filtered.isEmpty()&&tools.isEmpty())Text("Không tìm thấy chức năng.")
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun CreateMenu(onClose:()->Unit,go:(Int)->Unit,entry:(JSONObject)->Unit){
    ModalBottomSheet(onDismissRequest=onClose){
        Column(Modifier.padding(horizontal=20.dp).padding(bottom=28.dp)){
            AuraEyebrow("Quick capture")
            Heading("Tạo mới")
            val actions=listOf("Khoản chi","Khoản thu","Chuyển ví","Lịch hẹn","Việc nhà","Mua sắm","Mục tiêu","Tài liệu","Ghi chú")
            val icons=listOf(Icons.Rounded.NorthEast,Icons.Rounded.SouthWest,Icons.Rounded.SwapHoriz,Icons.Rounded.CalendarToday,Icons.Rounded.CheckCircle,Icons.Rounded.ShoppingBag,Icons.Rounded.Flag,Icons.Rounded.FolderOpen,Icons.Rounded.EditNote)
            repeat(3){r->Row{
                repeat(3){c->val i=r*3+c
                    Shortcut(actions[i],icons[i],Modifier.weight(1f)){onClose();if(i<3)entry(json("kind" to kinds[i]))else go(listOf(20,21,24,26,27,31)[i-3])}
                }
            }}
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun LifeModule(sp:LifeSpace,data:JSONObject,busy:Boolean,send:(JSONObject)->Unit,entry:(JSONObject)->Unit,go:(Int)->Unit){
    val ctx=LocalContext.current
    val io=rememberCoroutineScope()
    val feedback=LocalHapticFeedback.current
    val by=data.optString("by")
    var scope by rememberSaveable(sp.key){mutableIntStateOf(if(sp.key in listOf("health","career","vault","knowledge"))1 else 0)}
    var filter by rememberSaveable(sp.key){mutableIntStateOf(0)}
    var editor by remember{mutableStateOf<JSONObject?>(null)}
    var show by remember{mutableStateOf(false)}
    var select by remember{mutableStateOf<JSONObject?>(null)}
    var status by remember{mutableStateOf("")}
    var outputId by remember{mutableStateOf("")}
    var outputScope by remember{mutableStateOf("")}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        if(uri!=null)io.launch{
            status="Đang tải tệp…"
            status=withContext(Dispatchers.IO){runCatching{val bytes=Store(ctx).getDocument(outputScope,outputId);ctx.contentResolver.openOutputStream(uri)!!.use{it.write(bytes)};"Đã lưu tệp"}.getOrDefault("Không tải được tệp")}
        }
    }
    val all=lifeRows(data).filter{it.item.optString("domain")==sp.key&&it.scope==lanes[scope]}
    val list=all.map{it.item}.filter{filter==0||filter==1&&!it.optBoolean("done")||filter==2&&it.optBoolean("done")}
        .sortedWith(compareBy<JSONObject>{it.optBoolean("done")}.thenBy{dueDay(it).ifBlank{"9999"}}.thenBy{it.optString("time")})
    Form{
        AuraEyebrow(sp.key)
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(sp.title,Modifier.weight(1f),style=MaterialTheme.typography.headlineLarge)
            FilledIconButton(onClick={editor=null;show=true}){Icon(Icons.Rounded.Add,"Thêm")}
        }
        Choices(listOf("Gia đình","Riêng tôi"),scope){scope=it}
        if(sp.key=="shopping")Line("Tổng dự chi chưa mua",cash(all.filterNot{it.item.optBoolean("done")}.sumOf{it.item.optLong("value")}))
        if(sp.key=="goals")TextButton(onClick={go(13)}){Text("Mục tiêu tiết kiệm tài chính")}
        if(sp.key=="household"||sp.key=="time"||sp.key=="shopping")TextButton(onClick={go(18)}){Text("Xem lịch và việc từ sổ cũ")}
        if(sp.key=="automation")Text("Quy tắc bật sẽ tạo gợi ý và nhắc nhở trên máy. Không tự chuyển tiền.")
        if(sp.key=="health")Text("Ghi nhật ký, thói quen và lịch khám. Không chẩn đoán hoặc thay thế tư vấn y tế.",fontSize=13.sp)
        if(sp.key=="time"){
            val now=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                repeat(7){i->
                    val d=now.plusDays(i.toLong())
                    Column(horizontalAlignment=Alignment.CenterHorizontally){
                        Text(d.dayOfWeek.name.take(3),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(color=if(i==0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(12.dp)){Text(d.dayOfMonth.toString(),Modifier.padding(9.dp))}
                        Text(all.count{dueDay(it.item)==d.toString()}.toString(),fontSize=11.sp)
                    }
                }
            }
        }
        Choices(listOf("Tất cả","Chưa xong","Đã xong"),filter){filter=it}
        if(status.isNotBlank())Text(status,fontSize=13.sp)
        if(list.isEmpty())AuraEmpty("Chưa có gì ở đây","Thêm mục đầu tiên, POSTLAIN sẽ đưa nó vào đúng ngữ cảnh khi cần.","Thêm đầu tiên"){editor=null;show=true}
        list.forEach{v->
            val mine=v.optString("by")==by
            val canDone=mine||myItem(v,by)
            Row(Modifier.fillMaxWidth().clickable{select=v}.padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
                if(sp.key !in listOf("knowledge","vault","relationship"))Checkbox(checked=v.optBoolean("done"),enabled=!busy&&canDone,onCheckedChange={feedback.performHapticFeedback(HapticFeedbackType.LongPress);send(JSONObject(v.toString()).put("op","record").put("scope",lanes[scope]).put("done",it))})
                Column(Modifier.weight(1f)){
                    Text(v.optString("name"),fontWeight=FontWeight.Medium,fontSize=16.sp)
                    val due=dueDay(v)
                    val info=listOf(due,v.optString("time"),when(v.optString("assignee")){"A"->"Chồng";"B"->"Vợ";"both"->"Cả hai";else->"Riêng tôi"}).filter{it.isNotBlank()}.joinToString(" · ")
                    Text(info,fontSize=12.sp,color=if(due.isNotBlank()&&due<today()&&!v.optBoolean("done"))rust else MaterialTheme.colorScheme.onSurfaceVariant)
                    if(sp.key=="goals"&&v.optLong("value")>0){
                        LinearProgressIndicator(progress={(v.optLong("saved").toDouble()/v.optLong("value")).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().padding(top=6.dp))
                        Text(v.optLong("saved").toString()+" / "+v.optLong("value"),fontSize=12.sp)
                    }
                    if(sp.key=="shopping"&&v.optLong("value")>0)Text(cash(v.optLong("value")),fontSize=14.sp)
                    if(v.optString("note").isNotEmpty())Text(v.optString("note").take(95),fontSize=13.sp,maxLines=2)
                    if(v.optString("attachment").isNotEmpty())Text("Có tệp đính kèm",fontSize=12.sp)
                }
                Icon(Icons.Rounded.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
        }
    }
    select?.let{v->
        AlertDialog(onDismissRequest={select=null},title={Text(v.optString("name"))},text={
            Column(Modifier.verticalScroll(rememberScrollState())){
                if(v.optString("note").isNotBlank())Text(v.optString("note"))
                if(v.optString("attachment").isNotBlank())TextButton(onClick={outputId=v.optString("attachment");outputScope=lanes[scope];export.launch("Postlain-"+v.optString("name").take(45));select=null}){Text("Lưu tệp về máy")}
                if(sp.key=="shopping")TextButton(onClick={entry(json("scope" to lanes[scope],"value" to v.optLong("value"),"category" to "Mua sắm","note" to v.optString("name")));select=null}){Text("Ghi chi")}
                if(dueDay(v).isNotEmpty())TextButton(onClick={
                    val date=LocalDate.parse(dueDay(v));val time=runCatching{LocalTime.parse(v.optString("time"))}.getOrDefault(LocalTime.of(9,0))
                    val start=date.atTime(time).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli()
                    runCatching{ctx.startActivity(Intent(Intent.ACTION_INSERT,android.provider.CalendarContract.Events.CONTENT_URI).putExtra(android.provider.CalendarContract.Events.TITLE,v.optString("name")).putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,start).putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,start+3600000))}
                }){Text("Thêm vào lịch Android")}
                if(v.optString("by")==by)TextButton(onClick={editor=v;show=true;select=null}){Text("Chỉnh sửa")}
            }
        },confirmButton={TextButton(onClick={select=null}){Text("Đóng")}},dismissButton={if(v.optString("by")==by)TextButton(enabled=!busy,onClick={send(json("op" to "remove","scope" to lanes[scope],"id" to v.optString("id")));select=null}){Text("Xóa mục",color=rust)}})
    }
    if(show)ModalBottomSheet(onDismissRequest={show=false}){
        LifeEditor(sp,editor,lanes[scope],busy,{show=false}){send(it);show=false}
    }
}
@Composable fun LifeEditor(sp:LifeSpace,old:JSONObject?,lane:String,busy:Boolean,close:()->Unit,submit:(JSONObject)->Unit){
    val ctx=LocalContext.current
    val io=rememberCoroutineScope()
    var name by remember{mutableStateOf(old?.optString("name")?:"")}
    var note by remember{mutableStateOf(old?.optString("note")?:"")}
    var due by remember{mutableStateOf(old?.let{dueDay(it)}?:"")}
    var time by remember{mutableStateOf(old?.optString("time")?:"")}
    var assignee by remember{mutableIntStateOf(listOf("both","A","B").indexOf(old?.optString("assignee")).coerceAtLeast(0))}
    var repeat by remember{mutableIntStateOf(listOf("none","daily","weekly","monthly").indexOf(old?.optString("repeat")).coerceAtLeast(0))}
    var remind by remember{mutableStateOf(old?.optBoolean("remind")?:true)}
    var value by remember{mutableStateOf(old?.optLong("value")?.toString()?:"")}
    var saved by remember{mutableStateOf(old?.optLong("saved")?.toString()?:"")}
    var rule by remember{mutableIntStateOf(listOf("due","daily-budget","weekly-review").indexOf(old?.optString("rule")).coerceAtLeast(0))}
    var attachment by remember{mutableStateOf(old?.optString("attachment")?:"")}
    var uploading by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val file=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null)io.launch{
            uploading=true
            error=withContext(Dispatchers.IO){
                runCatching{
                    val mime=ctx.contentResolver.getType(uri)?:""
                    require(mime in listOf("application/pdf","image/jpeg","image/png","text/plain"))
                    val bytes=ctx.contentResolver.openInputStream(uri)!!.use{input->
                        val out=java.io.ByteArrayOutputStream()
                        val buffer=ByteArray(8192)
                        while(true){val n=input.read(buffer);if(n<0)break;out.write(buffer,0,n);require(out.size()<=2097152)}
                        out.toByteArray()
                    }
                    Store(ctx).uploadDocument(lane,bytes,mime)
                }.fold(onSuccess={id->withContext(Dispatchers.Main){attachment=id};"Đã tải tệp"},onFailure={"Tệp phải là PDF, JPG, PNG hoặc TXT tối đa 2 MB. Kiểm tra kết nối."})
            }
            uploading=false
        }
    }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=32.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Heading(if(old==null)"Thêm "+sp.title.lowercase() else "Chỉnh sửa")
        Text(if(lane=="shared")"Hai vợ chồng đều xem được" else "Chỉ hồ sơ của bạn",fontSize=13.sp)
        Field("Tên",name){name=it.take(60)}
        OutlinedTextField(note,{note=it.take(4000)},modifier=Modifier.fillMaxWidth(),label={Text("Nội dung")},minLines=2,maxLines=6)
        if(lane=="shared")Choices(listOf("Cả hai","Chồng","Vợ"),assignee){assignee=it}
        if(sp.key!="knowledge"){
            Field("Ngày · YYYY-MM-DD (tùy chọn)",due){due=it.take(10)}
            Field("Giờ · HH:mm",time){time=it.take(5)}
            if(sp.key!="vault")Choices(listOf("Một lần","Hàng ngày","Hàng tuần","Hàng tháng"),repeat){repeat=it}
            Row(verticalAlignment=Alignment.CenterVertically){Switch(remind,{remind=it});Text("  Nhắc nhở")}
        }
        if(sp.key=="shopping")Field("Dự chi (đồng)",value,number=true){value=it}
        if(sp.key=="goals"){Field("Mức cần đạt",value,number=true){value=it};Field("Đã thực hiện",saved,number=true){saved=it}}
        if(sp.key=="automation")Choices(listOf("Đến hạn","Hạn mức mỗi ngày","Tổng kết Chủ nhật"),rule){rule=it}
        if(sp.key=="vault"){
            OutlinedButton(enabled=!uploading,onClick={file.launch("*/*")}){Text(if(attachment.isBlank())"Đính kèm tệp" else "Thay tệp")}
            if(attachment.isNotBlank())Text("Đã đính kèm")
        }
        if(error.isNotBlank())Text(error,fontSize=13.sp)
        val valid=runCatching{if(due.isNotBlank())LocalDate.parse(due);if(time.isNotBlank())LocalTime.parse(time);true}.getOrDefault(false)
        Button(enabled=!busy&&!uploading&&valid&&name.isNotBlank()&&(repeat==0||due.isNotBlank())&&(due.isBlank()||due.startsWith("20")&&due.length==10)&&(time.isBlank()||time.length==5)&&(value.toLongOrNull()?:0)<=1000000000000L&&(saved.toLongOrNull()?:0)<=1000000000000L,modifier=Modifier.fillMaxWidth().height(52.dp),onClick={
            val b=json("op" to "record","kind" to "life","scope" to lane,"domain" to sp.key,"name" to name.trim(),"note" to note,
                "value" to (value.toLongOrNull()?:0L),"saved" to (saved.toLongOrNull()?:0L),"assignee" to if(lane=="personal")"private" else listOf("both","A","B")[assignee],
                "time" to time,"repeat" to listOf("none","daily","weekly","monthly")[repeat],"rule" to listOf("due","daily-budget","weekly-review")[rule],"remind" to remind,"attachment" to attachment)
            if(due.isNotBlank())b.put("due",due)
            if(old!=null)b.put("id",old.getString("id")).put("done",old.optBoolean("done"))
            submit(b)
        }){Text("Lưu")}
        TextButton(onClick=close){Text("Hủy")}
    }
}
@Composable fun Intelligence(data:JSONObject,go:(Int)->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var q by rememberSaveable{mutableStateOf("")}
    var answer by rememberSaveable{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    val report=data.latest()
    val advice=data.optJSONArray("advice").rows()
    Form{
        Heading("Intelligence")
        Text("Dựa trên sổ đã đồng bộ ngày "+data.optString("today"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(report!=null){
            Text(if(report.optLong("projected")<0)"Cần điều chỉnh chi tiêu" else "Dự kiến cuối kỳ",fontSize=16.sp)
            Text(cash(report.optLong("projected")),fontWeight=FontWeight.SemiBold,fontSize=34.sp)
            TextButton(onClick={go(8)}){Text("Xem giả định và mô phỏng")}
        }
        SectionTitle("Việc nên xem")
        if(advice.isEmpty())Text("Làm mới để nhận phân tích.")
        advice.take(12).forEach{a->
            Column(Modifier.fillMaxWidth().clickable{go(a.optInt("target",30))}.padding(vertical=8.dp)){
                Text(a.optString("title"),fontWeight=FontWeight.SemiBold,color=if(a.optInt("priority")>=3)rust else pine)
                Text(a.optString("detail"),fontSize=14.sp)
            }
            HorizontalDivider()
        }
        SectionTitle("Hỏi trợ lý")
        Text("Câu hỏi và số liệu tổng hợp được gửi tới Cloudflare AI khi bấm Gửi. Không gửi chứng từ, ghi chú hay giao dịch chi tiết.",fontSize=12.sp)
        OutlinedTextField(q,{q=it.take(500)},label={Text("Bạn muốn biết điều gì?")},modifier=Modifier.fillMaxWidth(),minLines=2)
        Button(enabled=!busy&&q.isNotBlank(),onClick={
            busy=true
            scope.launch{
                answer=withContext(Dispatchers.IO){runCatching{Store(ctx).ask(q)}.getOrDefault("Trợ lý chưa kết nối được. Dùng phân tích và mô phỏng ở trên.")}
                busy=false
            }
        }){Text(if(busy)"Đang phân tích…" else "Gửi")}
        if(answer.isNotBlank())Text(answer,fontSize=16.sp)
        TextButton(onClick={go(32)}){Text("Trung tâm nhắc nhở")}
    }
}
