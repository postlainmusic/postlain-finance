package com.postlain.finance

import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import org.json.*
import java.text.NumberFormat
import java.time.*
import java.util.Locale

val pine=Color(0xFF113F35)
val lime=Color(0xFFD4F897)
val paper=Color(0xFFF4F6F0)
val rust=Color(0xFFAB432B)
fun cash(n:Long)=NumberFormat.getIntegerInstance(Locale("vi","VN")).format(n)+" ₫"
fun JSONArray?.rows()=(0 until (this?.length()?:0)).map { this!!.getJSONObject(it) }
fun today()=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString()
fun role(name:String)=if(name=="husband" || name=="A") "Chồng" else "Vợ"

class MainActivity:ComponentActivity(){
    private lateinit var store:Store
    private var state by mutableStateOf(JSONObject())
    private var unlocked by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf("")
    private var expired by mutableStateOf(false)
    private var tab by mutableIntStateOf(0)
    private var ready by mutableStateOf(false)
    private val secured get()=Build.VERSION.SDK_INT>=30 && getSystemService(KeyguardManager::class.java).isDeviceSecure
    private fun unlock(){
        if(Build.VERSION.SDK_INT>=30 && secured){
            BiometricPrompt.Builder(this).setTitle("Mở POSTLAIN Finance")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build().authenticate(CancellationSignal(),mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
                    override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){
                        unlocked=true
                        runTask { store.sync() }
                    }
                })
        } else { unlocked=true; runTask { store.sync() } }
    }
    override fun onStop(){
        super.onStop()
        if(secured) unlocked=false
    }
    override fun onResume(){
        super.onResume()
        if(ready && unlocked && state.has("session") && !expired) runTask { store.sync() }
    }
    private fun runTask(action:()->Unit){
        if(busy) return
        busy=true
        message=""
        lifecycleScope.launch {
            val result=withContext(Dispatchers.IO){
                val error=runCatching { action() }.exceptionOrNull()
                error to runCatching { store.read() }.getOrNull()
            }
            val e=result.first
            state=result.second?:JSONObject()
            if(e is ApiError && e.status==401 && state.has("session")) expired=true
            if(e==null && state.has("session")) { expired=false }
            message=when {
                result.second==null -> "Không mở được bộ nhớ đã mã hóa."
                e==null -> ""
                e is ApiError -> when(e.status){
                    401 -> "Kiểm tra mật khẩu, mã kích hoạt hoặc đăng nhập lại."
                    409 -> "Dữ liệu đã đổi. Hãy làm mới rồi kiểm tra lại."
                    422 -> "Kiểm tra khoản thiếu và tỷ lệ đóng góp."
                    429 -> "Thử lại sau một phút."
                    else -> "Không lưu được. Kiểm tra ngày, số tiền và danh mục."
                }
                e is IllegalStateException -> "Hãy đồng bộ các khoản đang chờ trước."
                else -> "Chưa kết nối được. Chỉ các khoản có nhãn Chờ gửi đã lưu trên máy."
            }
            busy=false
            ready=true
        }
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        store=Store(this)
        runTask { }
        setContent {
            MaterialTheme(colorScheme=lightColorScheme(primary=pine,background=paper,surface=paper,secondaryContainer=lime)){
                val logged=state.has("session") && !expired
                val data=state.optJSONObject("data")
                val name=state.optString("login")
                val menu=listOf("Tổng quan","Thu chi","Chia tiền","Cá nhân")
                val icons=listOf(Icons.Rounded.Home,Icons.Rounded.ReceiptLong,Icons.Rounded.PieChart,Icons.Rounded.Person)
                Scaffold(bottomBar={
                    if(logged && unlocked && data!=null) NavigationBar(containerColor=Color.White){
                        menu.forEachIndexed { i,title ->
                            NavigationBarItem(selected=tab==i,onClick={ tab=i },
                                icon={ Icon(icons[i],null) },label={Text(title,fontSize=11.sp,maxLines=1)})
                        }
                    }
                }) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=18.dp)){
                        Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                            Text("POSTLAIN  /  FINANCE",Modifier.weight(1f),fontWeight=FontWeight.Bold,color=pine,letterSpacing=1.sp)
                            if(logged && unlocked) IconButton(enabled=!busy,onClick={runTask {store.sync()}}){Icon(Icons.Rounded.Refresh,"Đồng bộ")}
                        }
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if(message.isNotEmpty()) Text(message,color=rust)
                        val queue=state.optJSONArray("queue").rows()
                        if(logged && unlocked && queue.isNotEmpty()) Text("Chờ gửi · "+queue.size+" khoản chưa tính vào số dư",color=rust)
                        val send:(JSONObject)->Unit={ b -> runTask {store.send(b)} }
                        when {
                            !ready -> Unit
                            !logged -> Login(name,busy){n,p,c ->
                                unlocked=true
                                tab=0
                                runTask {store.login(n,p,c)}
                            }
                            !unlocked -> {
                                Heading("Sổ gia đình")
                                Button(onClick={unlock()},enabled=!busy){Text("Mở khóa · "+role(name))}
                            }
                            data==null -> Text("Bấm làm mới để tải sổ lần đầu.")
                            tab==0 -> Dashboard(data){tab=it}
                            tab==1 -> Ledger(data,queue,busy,send)
                            tab==2 -> Allocation(data,busy,send)
                            else -> Settings(name,busy,{a,b->runTask {store.login(name,a,"",b)}},{runTask {store.logout()}})
                        }
                    }
                }
            }
        }
    }
}

@Composable fun Heading(title:String)=Text(title,fontSize=26.sp,fontWeight=FontWeight.Bold,color=pine)
@Composable fun Panel(content:@Composable ColumnScope.()->Unit){
    Surface(color=Color.White,shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}
@Composable fun Line(title:String,value:String){
    Row(Modifier.fillMaxWidth()){
        Text(title,Modifier.weight(1f),color=pine)
        Text(value,fontWeight=FontWeight.SemiBold)
    }
}
@Composable fun Field(title:String,value:String,password:Boolean=false,number:Boolean=false,onValue:(String)->Unit){
    OutlinedTextField(value,{v->if(!number || v.all {it in '0'..'9'} && v.length<=13) onValue(v)},
        Modifier.fillMaxWidth(),label={Text(title)},singleLine=true,
        visualTransformation=if(password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=when{password->KeyboardType.Password;number->KeyboardType.Number;else->KeyboardType.Text}))
}
@Composable fun Choices(labels:List<String>,index:Int,choose:(Int)->Unit){
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        labels.forEachIndexed { i,n-> FilterChip(index==i,{choose(i)},{Text(n)}) }
    }
}
@Composable fun Form(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom=32.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable fun Login(existing:String,busy:Boolean,login:(String,String,String)->Unit){
    var who by remember {mutableIntStateOf(if(existing=="wife") 1 else 0)}
    var first by remember {mutableStateOf(false)}
    var code by remember {mutableStateOf("")}
    var password by remember {mutableStateOf("")}
    var again by remember {mutableStateOf("")}
    Form {
        Heading("Sổ nhà mình")
        Text("Mỗi người dùng tài khoản riêng. Lần đầu chọn Kích hoạt.")
        if(existing.isEmpty()){
            Choices(listOf("Chồng","Vợ"),who){who=it;code="";password="";again=""}
            Choices(listOf("Đăng nhập","Kích hoạt"),if(first) 1 else 0){first=it==1}
        } else Text(role(existing))
        if(first) Field("Mã dùng một lần",code,true){code=it}
        Field(if(first) "Đặt mật khẩu · tối thiểu 10 ký tự" else "Mật khẩu",password,true){password=it}
        if(first) Field("Nhập lại mật khẩu",again,true){again=it}
        Button(enabled=!busy && password.length>=10 && (!first || code.isNotBlank() && password==again),
            onClick={ login(if(who==0)"husband" else "wife",password,if(first)code else "") },modifier=Modifier.fillMaxWidth()){
            Text(if(first)"Kích hoạt tài khoản" else "Đăng nhập")
        }
    }
}
@Composable fun Settings(name:String,busy:Boolean,change:(String,String)->Unit,logout:()->Unit){
    var old by remember {mutableStateOf("")}
    var new by remember {mutableStateOf("")}
    var again by remember {mutableStateOf("")}
    Form {
        Heading(role(name))
        Text("Lương và phương án chia tiền hiển thị cho cả hai. Chi tiêu riêng chỉ hiện trên tài khoản của bạn.")
        Text("Dùng khóa màn hình hoặc sinh trắc học đã cài trên máy để mở lại sổ trên Android 11 trở lên.")
        Field("Mật khẩu hiện tại",old,true){old=it}
        Field("Mật khẩu mới · từ 10 ký tự",new,true){new=it}
        Field("Nhập lại",again,true){again=it}
        Button(enabled=!busy && old.isNotBlank() && new.length>=10 && new==again && old!=new,onClick={
            change(old,new);old="";new="";again=""
        }){Text("Đổi mật khẩu")}
        OutlinedButton(enabled=!busy,onClick=logout){Text("Đăng xuất và xóa bản lưu trên máy")}
    }
}
