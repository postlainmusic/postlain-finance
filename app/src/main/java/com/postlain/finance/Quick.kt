package com.postlain.finance

import android.content.Intent
import androidx.compose.runtime.saveable.rememberSaveable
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

val lanes=listOf("shared","personal")
val kinds=listOf("expense","income","transfer")
fun JSONObject.list(scope:Int,field:String)=optJSONObject(lanes[scope])?.optJSONArray(field).rows()
fun JSONObject.latest()=optJSONArray("reports").rows().lastOrNull()
@Composable fun Quick(data:JSONObject,seed:JSONObject,busy:Boolean,submit:(JSONObject)->Unit){
    val ctx=LocalContext.current
    val prefs=ctx.getSharedPreferences("entry-"+data.optString("by"),0)
    val feedback=androidx.compose.ui.platform.LocalHapticFeedback.current
    val edit=seed.optBoolean("edit")
    var lane by rememberSaveable {mutableIntStateOf(if(seed.has("scope")) lanes.indexOf(seed.optString("scope")).coerceAtLeast(0) else prefs.getInt("lane",0))}
    var kind by rememberSaveable {mutableIntStateOf(kinds.indexOf(seed.optString("kind")).coerceAtLeast(0))}
    var value by rememberSaveable {mutableStateOf(seed.optString("value"))}
    var day by rememberSaveable {mutableStateOf(seed.optString("date",today()))}
    var cat by rememberSaveable {mutableStateOf(seed.optString("category").ifEmpty{when(kind){1->"Thu khác";2->"Chuyển ví";else->prefs.getString("lastExpense","Ăn uống")?:"Ăn uống"}})}
    var account by rememberSaveable {mutableStateOf(seed.optString("account",prefs.getString("wallet","Tiền mặt")?:"Tiền mặt"))}
    var to by rememberSaveable {mutableStateOf(seed.optString("to").takeUnless{it=="null"}?:"")}
    var note by rememberSaveable {mutableStateOf(seed.optString("note"))}
    var more by rememberSaveable {mutableStateOf(edit)}
    var short by rememberSaveable {mutableStateOf(false)}
    var error by rememberSaveable {mutableStateOf("")}
    val amount=parseAmount(value)?.let {if(short && value.all{c->c.isDigit()}) it*1000 else it}
    val focus=remember{FocusRequester()}
    val scope=rememberCoroutineScope()
    fun phrase(raw:String){
        short=false
        value=raw.take(100)
        note=raw.take(240)
        categoryFor(raw)?.let {cat=it}
        if(raw.contains("momo",true))account="MoMo"
        if(raw.contains("tiền mặt",true))account="Tiền mặt"
        if(raw.contains("ngân hàng",true))account="Ngân hàng"
        if(raw.contains("riêng",true))lane=1
        if(raw.contains("chung",true))lane=0
        if(raw.contains("hôm qua",true))day=LocalDate.parse(today()).minusDays(1).toString()
        if(Regex("(?i)nhận|thưởng").containsMatchIn(raw))kind=1
    }
    fun scan(uri:android.net.Uri){
        scope.launch {
            error="Đang đọc hóa đơn…"
            val reader=com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                val img=withContext(Dispatchers.IO){com.google.mlkit.vision.common.InputImage.fromFilePath(ctx,uri)}
                val lines=reader.process(img).await().text.lines()
                val candidates=lines.flatMap {line->Regex("""\d{1,3}(?:[,. ]\d{3})+|\d{4,12}""").findAll(line).mapNotNull{parseAmount(it.value)}.toList()}
                val total=lines.lastOrNull{Regex("(?i)tổng|tong cong|total|thanh toán").containsMatchIn(it)}
                val guess=total?.let{Regex("""\d{1,3}(?:[,. ]\d{3})+|\d{4,12}""").findAll(it).lastOrNull()?.value}?:candidates.maxOrNull()?.toString()
                if(guess!=null){value=guess;short=false}
                error=if(guess==null)"Chưa thấy tổng tiền" else "Số tiền đọc từ ảnh, hãy kiểm tra trước khi lưu."
            }catch(e:Exception){error="Không đọc được ảnh"}finally{reader.close()}
        }
    }
    val photo=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->uri?.let{scan(it)}}
    val speech=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){r->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let{phrase(it)}
    }
    LaunchedEffect(Unit){
        if(seed.has("image"))scan(android.net.Uri.parse(seed.getString("image")))
        else if(seed.optBoolean("scan"))photo.launch("image/*")
        else if(value.isBlank())focus.requestFocus()
    }
    val categories=(if(kind==1) listOf("Thưởng","Làm thêm","Thu khác") else data.latest()?.optJSONArray("items").rows().map{it.optString("name")}+
        data.list(lane,"rows").asReversed().filter{it.optString("kind")=="expense"}.take(4).map{it.optString("category")}+
        listOf("Ăn uống","Đi lại","Mua sắm","Tiền nhà","Sức khỏe","Khác")).distinct()
    val wallets=(listOf("Tiền mặt","MoMo","Ngân hàng")+data.list(lane,"records").filter{it.optString("kind")=="wallet"}.map{it.optString("name")}+account).distinct()
    Form {
        AuraEyebrow(if(edit)"Chỉnh giao dịch" else "Ghi nhanh")
        Text(if(kind==0)"Chi bao nhiêu?" else if(kind==1)"Nhận bao nhiêu?" else "Chuyển bao nhiêu?",style=MaterialTheme.typography.headlineLarge)
        Choices(listOf("Chi","Thu","Chuyển"),kind){kind=it;cat=listOf("Ăn uống","Thu khác","Chuyển ví")[it]}
        BasicTextField(value,{raw->
            if(raw.length<=100){
                value=raw
                if(raw.any{it.isLetter()} && raw.contains(' '))phrase(raw)
            }
        },Modifier.fillMaxWidth().focusRequester(focus),singleLine=true,
            textStyle=TextStyle(color=pine,fontSize=if(value.length>12)30.sp else 52.sp,fontWeight=FontWeight.Medium,letterSpacing=(-1.6).sp),
            cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions=KeyboardOptions(keyboardType=if(more)KeyboardType.Text else KeyboardType.Number),
            decorationBox={inner->Box(Modifier.padding(vertical=8.dp)){if(value.isEmpty())Text(if(more)"Cơm trưa 45k" else "0 ₫",color=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.55f),fontSize=44.sp,fontWeight=FontWeight.Medium);inner()}})
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(if(amount==null)"Nhập số tiền hoặc viết tự nhiên" else cash(amount),Modifier.weight(1f),fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(enabled=!short && value.isNotEmpty() && value.length<=10 && value.all{it.isDigit()},onClick={value+="000"}){Text("000")}
            FilterChip(short,{short=!short},{Text("× 1.000")})
            TextButton(onClick={more=!more}){Text(if(more)"Bàn số" else "Nhập chữ")}
        }
        if(!edit)Choices(listOf("Quỹ chung","Riêng tôi"),lane){lane=it}
        if(kind!=2)Choices(categories,categories.indexOf(cat)){cat=categories[it]}
        Choices(wallets,wallets.indexOf(account)){account=wallets[it]}
        if(kind==2)Field("Ví nhận",to){to=it.take(60)}
        if(more){
            Field("Danh mục",cat){cat=it.take(60)}
            Field("Tên ví",account){account=it.take(60)}
        }
        if(!edit && amount!=null && lanes.indices.any {i->data.list(i,"rows").any{it.optLong("value")==amount && it.optString("date")==day}})
            Text("Có khoản cùng ngày và số tiền. Kiểm tra xem đã ghi chưa.",color=rust)
        Button(enabled=!busy && amount!=null && amount<=1000000000000L && validDay(day) && cat.isNotBlank() && account.isNotBlank() &&
            (kind!=2 || to.isNotBlank() && to.trim()!=account.trim()),modifier=Modifier.fillMaxWidth().height(58.dp),onClick={
            val row=json("op" to "put","scope" to lanes[lane],"value" to amount!!,"category" to cat.trim(),"date" to day,
                "account" to account.trim(),"note" to note.trim(),"kind" to kinds[kind])
            if(kind==2)row.put("to",to.trim())
            if(edit)row.put("id",seed.getString("id"))
            if(kind==0 && !edit)prefs.edit().putString("lastExpense",cat.trim()).apply()
            feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            prefs.edit().putInt("lane",lane).putString("wallet",account.trim()).apply()
            submit(row)
        }){Text((if(edit)"Cập nhật" else "Xong")+"  ·  "+cash(amount?:0),fontWeight=FontWeight.SemiBold)}
        AuraSection("Nhập bằng cách khác")
        Row {
            TextButton(onClick={photo.launch("image/*")}){Text("Quét hóa đơn")}
            TextButton(onClick={runCatching{speech.launch(Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"vi-VN")
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,"free_form"))}.onFailure{error="Máy chưa có nhận diện giọng nói"}}){Text("Giọng nói")}
        }
        if(error.isNotEmpty())Text(error)
        Field("Ghi chú",note){note=it.take(240)}
        Field("Ngày · YYYY-MM-DD",day){day=it}
        if(!validDay(day))Text("Kiểm tra lại ngày.",color=rust)
        Text("Lương nhập tại Kế hoạch. Chuyển ví chỉ thay đổi số dư giữa các ví cùng phạm vi.",fontSize=13.sp)
    }
}

