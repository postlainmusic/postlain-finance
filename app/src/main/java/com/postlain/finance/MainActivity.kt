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

val pine:Color @Composable get()=MaterialTheme.colorScheme.onBackground
val rust:Color @Composable get()=MaterialTheme.colorScheme.error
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
    private var seed by mutableStateOf(JSONObject())
    override fun onNewIntent(intent:android.content.Intent){
        super.onNewIntent(intent)
        route(intent)
    }
    private fun route(i:android.content.Intent){
        val a=i.action
        if(a=="life.advice")tab=30
        if(a in listOf("finance.spend","finance.earn","finance.food","finance.ride")){
            seed=json("kind" to if(a=="finance.earn") "income" else "expense",
                "category" to when(a){"finance.food"->"Ăn uống";"finance.ride"->"Đi lại";else->""})
            tab=2
        }
        if(a==android.content.Intent.ACTION_SEND){
            val uri=i.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)
            if(uri?.scheme=="content" && (i.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0){seed=json("image" to uri.toString());tab=2}
        }
    }
    fun writing()=busy || tab==2 || tab==3 || tab==5 || tab>=10
    private val secured get()=Build.VERSION.SDK_INT>=30 && getSystemService(KeyguardManager::class.java).isDeviceSecure
    private fun unlock(){
        if(Build.VERSION.SDK_INT>=30 && secured){
            BiometricPrompt.Builder(this).setTitle("Mở POSTLAIN Life")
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
        Updates.checkNow(this)
        if(ready && unlocked && state.has("session") && !expired) runTask { store.sync() }
    }
    private fun runTask(success:String="",action:()->Unit){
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
            if(e is ApiError && e.status==401 && e.reason=="unauthorized" && state.has("session")) expired=true
            if(e==null && state.has("session")) { expired=false }
            message=when {
                result.second==null -> "Không mở được bộ nhớ đã mã hóa."
                e==null -> success
                e is ApiError -> when(e.status){
                    401 -> "Kiểm tra mật khẩu hoặc đăng nhập lại."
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
        Reminders.schedule(this)
        runTask { }
        route(intent)
        setContent {
            val drafts=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            var theme by remember {mutableIntStateOf(getPreferences(0).getInt("theme",0))}
            val dark=theme>=2 || theme==0 && isSystemInDarkTheme()
            val colors=if(dark) darkColorScheme(primary=Color(0xFFB9D5AD),background=if(theme==3)Color.Black else Color(0xFF121412),surface=Color(0xFF202420),secondaryContainer=Color(0xFF303C30))
                else lightColorScheme(primary=Color(0xFF315E43),background=Color(0xFFF6F6F2),surface=Color(0xFFFFFFFF),secondaryContainer=Color(0xFFE3EBDF))
            MaterialTheme(colorScheme=colors){
                val logged=state.has("session") && !expired
                val data=state.optJSONObject("data")
                val name=state.optString("login")
                LaunchedEffect(logged,unlocked,tab){
                    while(logged && unlocked && tab in listOf(0,1,4,7,8,18,19,30)){
                        delay(10000)
                        if(busy || !hasWindowFocus())continue
                        val previous=state
                        val updated=withContext(Dispatchers.IO){runCatching{store.poll(previous)}.getOrNull()}
                        if(updated!=null && !busy && previous===state)state=updated
                    }
                }
                val menu=listOf("Hôm nay","Không gian","Tạo","Trợ lý","Cá nhân")
                val icons=listOf(Icons.Rounded.Home,Icons.Rounded.GridView,Icons.Rounded.Add,Icons.Rounded.AutoAwesome,Icons.Rounded.Person)
                val ids=listOf(0,4,2,30,6)
                var creating by remember {mutableStateOf(false)}
                val goto:(Int)->Unit={tab=it;creating=false}
                val write:(JSONObject)->Unit={b->
                    if(!busy) runTask {
                        store.send(b)
                    }
                }
                val entry:(JSONObject)->Unit={seed=it;tab=2}
                androidx.activity.compose.BackHandler(enabled=tab!=0 && logged && unlocked){tab=0}
                if(creating && logged && unlocked)CreateMenu({creating=false},goto,entry)
                Scaffold(bottomBar={
                    if(logged && unlocked && data!=null && tab!=2) NavigationBar(containerColor=colors.surface,tonalElevation=0.dp){
                        menu.forEachIndexed { i,title ->
                            NavigationBarItem(selected=tab==ids[i] || i==1 && tab in 19..29,onClick={if(i==2)creating=true else goto(ids[i])},
                                icon={if(i==2) Surface(shape=androidx.compose.foundation.shape.CircleShape,color=Color(0xFF315E43),contentColor=Color.White){
                                    Icon(icons[i],title,Modifier.padding(10.dp))
                                } else Icon(icons[i],title)},label={Text(title,fontSize=11.sp,maxLines=1)})
                        }
                    }
                }) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=19.dp)){
                        Row(Modifier.fillMaxWidth().height(54.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                            if((tab>=5 || tab==2) && unlocked && logged) IconButton(onClick={tab=0}){Icon(Icons.Rounded.ArrowBack,"Quay lại")}
                            Text(if(logged && unlocked) "POSTLAIN   LIFE / "+role(name) else "POSTLAIN   LIFE",Modifier.weight(1f),fontWeight=FontWeight.Black,letterSpacing=1.sp,fontSize=13.sp,maxLines=1)
                            if(logged && unlocked){
                                IconButton(onClick={tab=4}){Icon(Icons.Rounded.Search,"Tìm dịch vụ")}
                                IconButton(enabled=!busy,onClick={runTask {store.sync()}}){Icon(Icons.Rounded.Refresh,"Đồng bộ")}
                                IconButton(onClick={tab=32}){Icon(Icons.Rounded.NotificationsNone,"Nhắc nhở")}
                            }
                        }
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                        if(message.isNotEmpty()) Text(message,color=rust,fontSize=13.sp)
                        if(Updates.needPermission && logged && unlocked && tab!=6) TextButton(onClick={tab=6}){Text("Có bản mới · Mở Cài đặt")}
                        val queue=state.optJSONArray("queue").rows()
                        if(logged && unlocked && queue.isNotEmpty()) Text("Chờ gửi · "+queue.size+" khoản chưa tính vào số dư",color=rust)
                        when {
                            !ready -> Unit
                            !logged -> Login(name,busy){n,p ->
                                unlocked=true
                                runTask {store.login(n,p)}
                            }
                            !unlocked -> {
                                Heading("Sổ gia đình")
                                Button(onClick={unlock()},enabled=!busy){Text("Mở khóa · "+role(name))}
                            }
                            data==null -> Text("Bấm làm mới để tải sổ lần đầu.")
                            tab==0 -> TodaySpace(data,state,goto,entry)
                            tab==19 -> Home(data,state,goto,entry){key->runTask{store.hint(remove=key)}}
                            tab==30 -> Intelligence(data,goto)
                            tab==32 -> ReminderSettings()
                            spaces.any{it.tab==tab && it.key!="finance"} -> key(tab){LifeModule(spaces.first{it.tab==tab},data,busy,write,entry,goto)}
                            tab==1 -> Ledger(data,queue,busy,write,entry)
                            tab==2 -> drafts.SaveableStateProvider(seed.hashCode()) { Quick(data,seed,busy){b->
                                if(!busy){
                                    val hint=seed.optString("key")
                                    runTask {store.send(b);if(hint.isNotEmpty())store.hint(remove=hint)}
                                    tab=1
                                }
                            }}
                            tab==3 -> Allocation(data,busy,write)
                            tab==4 -> SpaceIndex(goto)
                            tab==7 -> Reports(data)
                            tab==8 -> Outlook(data)
                            tab==9 -> Calculator()
                            tab==18 -> Family(data,busy,write,goto,entry)
                            tab in 10..17 -> Assets(data,busy,write,entry,tab-10)
                            tab==5 -> Assets(data,busy,write,entry)
                            else -> Settings(name,busy,{a,b->runTask("Đã đổi mật khẩu.") {store.login(name,a,b)}},{runTask {store.logout()}},
                                theme,{theme=it;getPreferences(0).edit().putInt("theme",it).apply()},
                                state.optBoolean("listen"),{on->runTask{store.listen(on)}},{runTask{store.revoke()}})
                        }
                    }
                }
            }
        }
    }
}
@Composable fun Heading(title:String)=Text(title,fontSize=26.sp,fontWeight=FontWeight.Bold,color=pine)
@Composable fun Panel(content:@Composable ColumnScope.()->Unit){
    Surface(shape=RoundedCornerShape(15.dp),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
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
        Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),label={Text(title)},singleLine=true,
        visualTransformation=if(password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=when{password->KeyboardType.Password;number->KeyboardType.Number;else->KeyboardType.Text}))
}
@Composable fun Choices(labels:List<String>,index:Int,choose:(Int)->Unit){
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        labels.forEachIndexed { i,n-> Surface(onClick={choose(i)},shape=RoundedCornerShape(12.dp),
            color=if(index==i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface){
            Text(n,Modifier.padding(horizontal=14.dp,vertical=12.dp),fontSize=14.sp,fontWeight=FontWeight.Medium,color=if(index==i)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
        } }
    }
}
@Composable fun Form(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom=32.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable fun Login(existing:String,busy:Boolean,login:(String,String)->Unit){
    var who by remember {mutableIntStateOf(if(existing=="wife") 1 else 0)}
    var password by remember {mutableStateOf("")}
    Form {
        Spacer(Modifier.height(32.dp))
        Icon(Icons.Rounded.AccountBalanceWallet,null,Modifier.size(48.dp),tint=MaterialTheme.colorScheme.primary)
        Heading("Cuộc sống của hai ta")
        Text("Chọn hồ sơ để bắt đầu.")
        if(existing.isEmpty()){
            Choices(listOf("Chồng","Vợ"),who){who=it;password=""}
        } else Text(role(existing))
        Field("Mật khẩu",password,true){password=it}
        Button(enabled=!busy && password.isNotEmpty(),
            onClick={login(if(who==0)"husband" else "wife",password)},modifier=Modifier.fillMaxWidth()){
            Text("Đăng nhập")
        }
        Text("Đổi mật khẩu trong Cài đặt sau khi đăng nhập.",fontSize=13.sp)
    }
}
@Composable fun Settings(name:String,busy:Boolean,change:(String,String)->Unit,logout:()->Unit,theme:Int,pick:(Int)->Unit,listen:Boolean,toggle:(Boolean)->Unit,revoke:()->Unit){
    val ctx=androidx.compose.ui.platform.LocalContext.current
    var old by remember {mutableStateOf("")}
    var new by remember {mutableStateOf("")}
    var again by remember {mutableStateOf("")}
    Form {
        Heading("Cài đặt · "+role(name))
        UpdateSettings()
        Text("Đổi mật khẩu",fontWeight=FontWeight.Bold)
        Field("Mật khẩu hiện tại",old,true){old=it}
        Field("Mật khẩu mới",new,true){new=it}
        Field("Nhập lại",again,true){again=it}
        Button(enabled=!busy && old.isNotEmpty() && new.isNotEmpty() && new==again && old!=new,onClick={
            change(old,new);old="";new="";again=""
        }){Text("Đổi mật khẩu")}
        Choices(listOf("Hệ thống","Sáng","Tối","AMOLED"),theme,pick)
        Text("Đối chiếu thông báo",fontWeight=FontWeight.Bold)
        Text("Android cấp quyền đọc thông báo toàn máy. Finance chỉ lọc các ứng dụng ví và ngân hàng hỗ trợ, lưu gợi ý số tiền trên máy, chờ bạn duyệt. Tắt để xóa gợi ý.")
        Row {Switch(checked=listen,onCheckedChange=toggle,enabled=!busy)
            TextButton(onClick={ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Quyền thông báo")}}
        OutlinedButton(onClick=revoke,enabled=!busy){Text("Đăng xuất thiết bị khác")}
        Text("Lương và phương án chia tiền hiển thị cho cả hai. Chi tiêu riêng chỉ hiện trên tài khoản của bạn.")
        Text("Dùng khóa màn hình hoặc sinh trắc học đã cài trên máy để mở lại sổ trên Android 11 trở lên.")
        OutlinedButton(enabled=!busy,onClick=logout){Text("Đăng xuất và xóa bản lưu trên máy")}
    }
}
