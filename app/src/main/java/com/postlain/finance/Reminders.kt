package com.postlain.finance

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.*
import java.util.concurrent.TimeUnit

object Reminders {
    private const val channel="life-reminders"
    fun prefs(ctx:Context)=ctx.getSharedPreferences("life-reminders",Context.MODE_PRIVATE)
    fun allowed(ctx:Context)=Build.VERSION.SDK_INT<33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
    fun schedule(ctx:Context){
        val wm=WorkManager.getInstance(ctx)
        if(prefs(ctx).getBoolean("enabled",false))
            wm.enqueueUniquePeriodicWork("life-reminders",ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(15,TimeUnit.MINUTES).build())
        else wm.cancelUniqueWork("life-reminders")
    }
    fun quiet(hour:Int,start:Int,end:Int)=if(start==end)false else if(start<end)hour in start until end else hour>=start||hour<end
    fun deliver(ctx:Context,state:org.json.JSONObject){
        val p=prefs(ctx)
        if(!state.has("session")||!p.getBoolean("enabled",false)||!allowed(ctx))return
        val now=ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))
        if(quiet(now.hour,p.getInt("start",22),p.getInt("end",7)))return
        val data=state.optJSONObject("data")?:return
        if(data.optString("today")!=now.toLocalDate().toString())return
        val key=now.toLocalDate().toString()+":"+state.optString("login")
        val sent=if(p.getString("day","")==key)p.getString("sent","")!!.split(",").filter{it.isNotEmpty()}.toMutableSet() else mutableSetOf()
        val advice=data.optJSONArray("advice").rows().filter{it.optInt("priority")>0}
        val next=advice.firstOrNull{a->
            val target=a.optInt("target")
            val finance=target in listOf(1,3,7,8,14,19)
            val timeOk=if(a.optString("id").startsWith("due-")) {
                val row=lifeRows(data).firstOrNull{"due-"+it.item.optString("id")==a.optString("id")}?.item
                row==null || dueDay(row)<now.toLocalDate().toString() || dueDay(row)==now.toLocalDate().toString() && (row.optString("time").isBlank()||row.optString("time")<=now.toLocalTime().toString().take(5))
            } else true
            timeOk && p.getBoolean(if(finance)"finance" else "life",true) && a.optString("id").hashCode().toString() !in sent
        }?:return
        if(sent.size>=3)return
        val manager=ctx.getSystemService(NotificationManager::class.java)
        if(!manager.areNotificationsEnabled())return
        manager.createNotificationChannel(NotificationChannel(channel,"Nhắc nhở cuộc sống",NotificationManager.IMPORTANCE_DEFAULT))
        val intent=PendingIntent.getActivity(ctx,123,Intent(ctx,MainActivity::class.java).setAction("life.advice").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(900+sent.size,Notification.Builder(ctx,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("POSTLAIN Life").setContentText("Có việc cần xem trong ứng dụng").setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(intent).setAutoCancel(true).build())
        sent.add(next.optString("id").hashCode().toString())
        p.edit().putString("day",key).putString("sent",sent.joinToString(",")).apply()
    }
}
class ReminderWorker(ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
    override suspend fun doWork():Result=withContext(Dispatchers.IO){
        runCatching{
            val s=Store(applicationContext)
            if(s.read().has("session")){runCatching{s.sync()};Reminders.deliver(applicationContext,s.read())}
        }.fold({Result.success()},{Result.retry()})
    }
}
@Composable fun ReminderSettings(){
    val ctx=LocalContext.current
    val p=Reminders.prefs(ctx)
    var enabled by remember{mutableStateOf(p.getBoolean("enabled",false)&&Reminders.allowed(ctx))}
    var finance by remember{mutableStateOf(p.getBoolean("finance",true))}
    var life by remember{mutableStateOf(p.getBoolean("life",true))}
    var start by remember{mutableIntStateOf(p.getInt("start",22))}
    var end by remember{mutableIntStateOf(p.getInt("end",7))}
    fun set(on:Boolean){enabled=on;p.edit().putBoolean("enabled",on).apply();Reminders.schedule(ctx)}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){set(it)}
    Form{
        Heading("Nhắc nhở")
        Row(verticalAlignment=Alignment.CenterVertically){Switch(enabled,{if(it&&!Reminders.allowed(ctx)&&Build.VERSION.SDK_INT>=33)request.launch(Manifest.permission.POST_NOTIFICATIONS)else set(it)});Text("  Bật thông báo")}
        Row(verticalAlignment=Alignment.CenterVertically){Switch(finance,{finance=it;p.edit().putBoolean("finance",it).apply()});Text("  Tài chính")}
        Row(verticalAlignment=Alignment.CenterVertically){Switch(life,{life=it;p.edit().putBoolean("life",it).apply()});Text("  Cuộc sống")}
        Text("Giờ yên tĩnh (giờ Việt Nam)")
        Text("Từ "+start+":00")
        Slider(value=start.toFloat(),onValueChange={start=it.toInt();p.edit().putInt("start",start).apply()},valueRange=0f..23f,steps=22)
        Text("Đến "+end+":00")
        Slider(value=end.toFloat(),onValueChange={end=it.toInt();p.edit().putInt("end",end).apply()},valueRange=0f..23f,steps=22)
        Text("Tối đa ba thông báo mỗi ngày, không hiện nội dung riêng tư trên màn hình khóa. Android có thể trì hoãn lịch nền.")
        OutlinedButton(onClick={WorkManager.getInstance(ctx).enqueueUniqueWork("life-check",ExistingWorkPolicy.KEEP,OneTimeWorkRequestBuilder<ReminderWorker>().build())}){Text("Kiểm tra ngay")}
    }
}
