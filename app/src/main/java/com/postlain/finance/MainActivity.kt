package com.postlain.finance

import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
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
        if(a=="life.advice")tab=0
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
        store=Store(this)
        Reminders.schedule(this)
        runTask { }
        route(intent)
        setContent {
            val drafts=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            var theme by remember {mutableIntStateOf(getPreferences(0).getInt("theme",0))}
            val dark=theme>=2 || theme==0 && isSystemInDarkTheme()
            AuraTheme(dark=dark,amoled=theme==3){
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
                val menu=listOf(
                    AuraDestination("Hôm nay",Icons.Rounded.Home,0),
                    AuraDestination("Tiền",Icons.Rounded.AccountBalanceWallet,19),
                    AuraDestination("Tạo",Icons.Rounded.Add,2),
                    AuraDestination("Cuộc sống",Icons.Rounded.GridView,4),
                    AuraDestination("Chúng ta",Icons.Rounded.People,25)
                )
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
                Scaffold(
                    containerColor=MaterialTheme.colorScheme.background,
                    bottomBar={if(logged && unlocked && data!=null && tab!=2) AuraBottomBar(menu,tab,{goto(it)},{creating=true})}
                ) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=20.dp)){
                        Row(Modifier.fillMaxWidth().height(54.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                            if((tab>=5 || tab==2) && unlocked && logged && tab!=18 && tab!=19) IconButton(onClick={tab=0}){Icon(Icons.Rounded.ArrowBack,"Quay lại")}
                            Column(Modifier.weight(1f)){Text("POSTLAIN LIFE",fontWeight=FontWeight.Bold,letterSpacing=1.35.sp,fontSize=11.sp,maxLines=1);if(logged&&unlocked)Text(role(name),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                            if(logged && unlocked){
                                IconButton(onClick={tab=4}){Icon(Icons.Rounded.Search,"Tìm")}
                                IconButton(onClick={tab=32}){Icon(Icons.Rounded.NotificationsNone,"Nhắc nhở")}
                            }
                        }
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                        if(message.isNotEmpty()) Text(message,color=if(message.startsWith("Đã"))MaterialTheme.colorScheme.primary else rust,fontSize=13.sp)
                        if(Updates.needPermission && logged && unlocked && tab!=6) TextButton(onClick={tab=6}){Text("Có bản mới · Mở Cài đặt")}
                        val queue=state.optJSONArray("queue").rows()
                        if(logged && unlocked && queue.isNotEmpty()) Text("Đã lưu trên máy · "+queue.size+" thay đổi đang chờ đồng bộ",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                        AnimatedContent(targetState=tab,transitionSpec={fadeIn(tween(180)) togetherWith fadeOut(tween(120))},label="screen"){currentTab->
                            when {
                                !ready -> AuraLoading()
                                !logged -> Login(name,busy){n,p -> unlocked=true;runTask {store.login(n,p)}}
                                !unlocked -> {
                                    Spacer(Modifier.height(56.dp))
                                    AuraEyebrow("POSTLAIN LIFE")
                                    Text("Chào lại, "+role(name)+".",style=MaterialTheme.typography.displayLarge)
                                    Spacer(Modifier.height(18.dp))
                                    Button(onClick={unlock()},enabled=!busy,modifier=Modifier.fillMaxWidth().height(54.dp)){Text("Mở khóa")}
                                }
                                data==null -> AuraEmpty("Chưa có dữ liệu trên máy","POSTLAIN sẽ tự đồng bộ khi kết nối trở lại.")
                                currentTab==0 -> TodaySpace(data,state,goto,entry)
                                currentTab==19 -> Home(data,state,goto,entry){key->runTask{store.hint(remove=key)}}
                                currentTab==30 -> TodaySpace(data,state,goto,entry)
                                currentTab==32 -> ReminderSettings()
                                currentTab==25 -> UsSpace(data,goto)
                                spaces.any{it.tab==currentTab && it.key!="finance"} -> key(currentTab){LifeModule(spaces.first{it.tab==currentTab},data,busy,write,entry,goto)}
                                currentTab==1 -> Ledger(data,queue,busy,write,entry)
                                currentTab==2 -> drafts.SaveableStateProvider(seed.hashCode()) { Quick(data,seed,busy){b->
                                    if(!busy){val hint=seed.optString("key");runTask {store.send(b);if(hint.isNotEmpty())store.hint(remove=hint)};tab=1}
                                }}
                                currentTab==3 -> Allocation(data,busy,write)
                                currentTab==4 -> SpaceIndex(goto)
                                currentTab==7 -> Reports(data)
                                currentTab==8 -> Outlook(data)
                                currentTab==9 -> Calculator()
                                currentTab==18 -> Family(data,busy,write,goto,entry)
                                currentTab in 10..17 -> Assets(data,busy,write,entry,currentTab-10)
                                currentTab==5 -> Assets(data,busy,write,entry)
                                else -> Settings(name,busy,{oldPass,newPass->runTask("Đã đổi mật khẩu.") {store.login(name,oldPass,newPass)}},{runTask {store.logout()}},
                                    theme,{theme=it;getPreferences(0).edit().putInt("theme",it).apply()},
                                    state.optBoolean("listen"),{on->runTask{store.listen(on)}},{runTask{store.revoke()}})
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable fun Heading(title:String)=Text(title,style=MaterialTheme.typography.headlineLarge,color=pine)
@Composable fun Panel(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
        HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.55f))
        Spacer(Modifier.height(2.dp))
        content()
        Spacer(Modifier.height(2.dp))
    }
}
@Composable fun Line(title:String,value:String){
    Row(Modifier.fillMaxWidth()){
        Text(title,Modifier.weight(1f),color=pine)
        Text(value,fontWeight=FontWeight.SemiBold)
    }
}
@Composable fun Field(title:String,value:String,password:Boolean=false,number:Boolean=false,onValue:(String)->Unit){
    TextField(value,{v->if(!number || v.all {it in '0'..'9'} && v.length<=13) onValue(v)},
        Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),label={Text(title)},singleLine=true,
        visualTransformation=if(password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=when{password->KeyboardType.Password;number->KeyboardType.Number;else->KeyboardType.Text}),
        colors=TextFieldDefaults.colors(unfocusedContainerColor=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.55f),focusedContainerColor=MaterialTheme.colorScheme.surfaceVariant,unfocusedIndicatorColor=Color.Transparent,focusedIndicatorColor=Color.Transparent))
}
@Composable fun Choices(labels:List<String>,index:Int,choose:(Int)->Unit){
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        labels.forEachIndexed { i,n-> Surface(onClick={choose(i)},shape=RoundedCornerShape(12.dp),
            color=if(index==i) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.6f)){
            Text(n,Modifier.padding(horizontal=14.dp,vertical=12.dp),fontSize=14.sp,fontWeight=FontWeight.Medium,color=if(index==i)MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface)
        } }
    }
}
@Composable fun Form(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(top=8.dp,bottom=40.dp),
        verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
}
@Composable fun Login(existing:String,busy:Boolean,login:(String,String)->Unit){
    var who by remember {mutableIntStateOf(if(existing=="wife") 1 else 0)}
    var password by remember {mutableStateOf("")}
    Form {
        Spacer(Modifier.height(32.dp))
        AuraEyebrow("POSTLAIN LIFE")
        Text("Hai người.\nMột nhịp sống.",style=MaterialTheme.typography.displayLarge)
        Text("Tiền bạc, lịch trình và những kế hoạch chung ở đúng chỗ.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(existing.isEmpty()){
            Choices(listOf("Chồng","Vợ"),who){who=it;password=""}
        } else Text(role(existing))
        Field("Mật khẩu",password,true){password=it}
        Button(enabled=!busy && password.isNotEmpty(),
            onClick={login(if(who==0)"husband" else "wife",password)},modifier=Modifier.fillMaxWidth()){
            Text("Đăng nhập")
        }
        Text("Dữ liệu riêng của mỗi người vẫn tách biệt.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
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
