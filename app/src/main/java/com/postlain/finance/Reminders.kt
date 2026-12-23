package com.postlain.finance

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.*
import com.postlain.finance.ui.theme.*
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
    fun ensureChannel(ctx: Context) {
        val manager = ctx.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(channel, "Nhắc nhở thông minh", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Nhắc hóa đơn, việc nhà, lịch hẹn và biến động quan trọng"
                enableVibration(true)
            }
        )
    }
    fun testNow(ctx: Context): String {
        if (!allowed(ctx)) return "Chưa cấp quyền thông báo cho ứng dụng. Hãy bật quyền trước."
        val manager = ctx.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return "Thông báo của POSTLAIN Life đang bị tắt trong Cài đặt máy."
        ensureChannel(ctx)
        val ch = manager.getNotificationChannel(channel)
        if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) {
            return "Kênh 'Nhắc nhở thông minh' đang bị tắt tiếng trong Cài đặt máy."
        }
        val intent = PendingIntent.getActivity(
            ctx,
            124,
            Intent(ctx, MainActivity::class.java).setAction("life.advice").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = Notification.Builder(ctx, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("POSTLAIN Life")
            .setContentText("Thông báo đang hoạt động tốt trên máy của bạn.")
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        manager.notify(999, notif)
        return "Đã gửi thông báo thử. Kiểm tra thanh thông báo trên máy."
    }
    fun deliver(ctx:Context,state:org.json.JSONObject){
        val p=prefs(ctx)
        if(!state.has("session")||!p.getBoolean("enabled",false)||!allowed(ctx))return
        val now=ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))
        if(quiet(now.hour,p.getInt("start",22),p.getInt("end",7)))return
        val data=state.optJSONObject("data")?:return
        if(data.optString("today")!=now.toLocalDate().toString())return
        val key=now.toLocalDate().toString()+":"+state.optString("login")
        val sent=if(p.getString("day","")==key)p.getString("sent","")!!.split(",").filter{it.isNotEmpty()}.toMutableSet() else mutableSetOf()
        val onlyImportant=p.getBoolean("importantOnly",false)
        val minPriority=if(onlyImportant) 2 else 1
        val advice=data.optJSONArray("insights").rows().ifEmpty { data.optJSONArray("advice").rows() }
            .filter{it.optInt("priority")>=minPriority}
        val next=advice.firstOrNull{a->
            val target=a.optInt("target")
            val domain=a.optString("domain")
            val enabledGroup=when{
                domain=="finance" || target in listOf(1,3,7,8,14,19) -> p.getBoolean("finance",true)
                domain=="health" || target==22 -> p.getBoolean("health",true)
                domain=="career" || target==23 -> p.getBoolean("career",true)
                else -> p.getBoolean("life",true)
            }
            val timeOk=if(a.optString("id").startsWith("due-")) {
                val row=lifeRows(data).firstOrNull{"due-"+it.item.optString("id")==a.optString("id")}?.item
                row==null || dueDay(row)<now.toLocalDate().toString() || dueDay(row)==now.toLocalDate().toString() && (row.optString("time").isBlank()||row.optString("time")<=now.toLocalTime().toString().take(5))
            } else true
            timeOk && enabledGroup && a.optString("id").hashCode().toString() !in sent
        }?:return
        if(sent.size>=4)return
        val manager=ctx.getSystemService(NotificationManager::class.java)
        if(!manager.areNotificationsEnabled())return
        ensureChannel(ctx)
        val intent=PendingIntent.getActivity(ctx,123,Intent(ctx,MainActivity::class.java).setAction("life.advice").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val publicVer=Notification.Builder(ctx,channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("POSTLAIN Life")
            .setContentText("Có nhắc nhở mới cần xem.")
            .build()
        val notif=Notification.Builder(ctx,channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(next.optString("title").ifBlank{"POSTLAIN Life"})
            .setContentText(next.optString("body").ifBlank{next.optString("detail").ifBlank{"Có việc cần xem trong ứng dụng"}})
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVer)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        manager.notify(900+sent.size,notif)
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
@Composable fun ReminderSettings(data:org.json.JSONObject?=null){
    val ctx=LocalContext.current
    val p=LocalGlassPalette.current
    val prefs=Reminders.prefs(ctx)
    var enabled by remember{mutableStateOf(prefs.getBoolean("enabled",false)&&Reminders.allowed(ctx))}
    var finance by remember{mutableStateOf(prefs.getBoolean("finance",true))}
    var life by remember{mutableStateOf(prefs.getBoolean("life",true))}
    var career by remember{mutableStateOf(prefs.getBoolean("career",true))}
    var health by remember{mutableStateOf(prefs.getBoolean("health",true))}
    var importantOnly by remember{mutableStateOf(prefs.getBoolean("importantOnly",false))}
    var start by remember{mutableIntStateOf(prefs.getInt("start",22))}
    var end by remember{mutableIntStateOf(prefs.getInt("end",7))}
    fun set(on:Boolean){enabled=on;prefs.edit().putBoolean("enabled",on).apply();Reminders.schedule(ctx)}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){set(it)}
    val quietPresets=listOf(Triple("22:00 – 07:00",22,7),Triple("23:00 – 06:30",23,6),Triple("21:30 – 07:00",21,7),Triple("Tắt",0,0))
    val alerts=data?.optJSONArray("insights").rows().ifEmpty { data?.optJSONArray("advice").rows() }.filter{it.optInt("priority")>0}.take(6)

    Form{
        AuraEyebrow("NHẮC NHỞ & GIỜ YÊN LẶNG")
        Heading("Nhắc nhở thông minh")
        GlassCard(elevated=true,radius=22.dp){
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("Bật thông báo",fontWeight=FontWeight.SemiBold,color=p.ink)
                    Text("Ẩn chi tiết trên màn khóa, hiện rõ khi mở máy.",fontSize=12.sp,color=p.inkMuted)
                }
                Switch(enabled,{if(it&&!Reminders.allowed(ctx)&&Build.VERSION.SDK_INT>=33)request.launch(Manifest.permission.POST_NOTIFICATIONS)else set(it)})
            }
            HorizontalDivider(Modifier.padding(vertical=8.dp),color=p.divider)
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("Chỉ việc thật sự quan trọng",fontWeight=FontWeight.Medium,color=p.ink)
                    Text("Lọc bớt thông báo nhẹ để tránh làm phiền.",fontSize=12.sp,color=p.inkMuted)
                }
                Switch(importantOnly,{importantOnly=it;prefs.edit().putBoolean("importantOnly",it).apply()})
            }
        }

        GlassCard(radius=22.dp){
            AuraEyebrow("Nhóm theo dõi")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                GlassPill("Tài chính",finance,{finance=!finance;prefs.edit().putBoolean("finance",finance).apply()})
                GlassPill("Cuộc sống",life,{life=!life;prefs.edit().putBoolean("life",life).apply()})
                GlassPill("Công việc",career,{career=!career;prefs.edit().putBoolean("career",career).apply()},accent=p.gold)
                GlassPill("Sức khỏe",health,{health=!health;prefs.edit().putBoolean("health",health).apply()},accent=p.gold)
            }
        }

        GlassCard(radius=22.dp){
            AuraEyebrow("Giờ yên tĩnh (Việt Nam)")
            Spacer(Modifier.height(4.dp))
            Text(if(start==end)"Đang tắt giờ yên tĩnh" else "Từ %02d:00 đến %02d:00".format(start,end),fontWeight=FontWeight.SemiBold,color=p.ink)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                quietPresets.forEach{(label,s,e)->
                    GlassPill(label,start==s&&end==e,{start=s;end=e;prefs.edit().putInt("start",s).putInt("end",e).apply()})
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Chỉnh nhanh giờ bắt đầu / kết thúc",fontSize=12.sp,color=p.inkMuted)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf(21,22,23,0).forEach{h->
                    GlassPill("Từ ${h}h",start==h,{start=h;prefs.edit().putInt("start",h).apply()})
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf(5,6,7,8).forEach{h->
                    GlassPill("Đến ${h}h",end==h,{end=h;prefs.edit().putInt("end",h).apply()},accent=p.gold)
                }
            }
        }

        if(alerts.isNotEmpty()){
            AuraSection("Gợi ý đáng chú ý hiện tại")
            alerts.forEach{a->
                GlassCard(radius=18.dp){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(a.optString("title"),Modifier.weight(1f),fontWeight=FontWeight.SemiBold,color=p.ink)
                        if(a.has("score")) GlassBadge("${a.optInt("score")} điểm",if(a.optInt("priority")>=3)p.coral else p.gold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(a.optString("body").ifBlank{a.optString("detail")},fontSize=13.sp,color=p.inkMuted)
                }
            }
        }

        var testStatus by remember { mutableStateOf("") }
        LaunchedEffect(Unit) { Reminders.ensureChannel(ctx) }
        OutlinedButton(
            onClick = {
                if (!Reminders.allowed(ctx) && Build.VERSION.SDK_INT >= 33) {
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    testStatus = Reminders.testNow(ctx)
                    WorkManager.getInstance(ctx).enqueueUniqueWork(
                        "life-check",
                        ExistingWorkPolicy.REPLACE,
                        OneTimeWorkRequestBuilder<ReminderWorker>().build()
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Gửi thông báo thử ngay")
        }
        if (testStatus.isNotEmpty()) {
            Text(testStatus, fontSize = 12.5.sp, color = if (testStatus.startsWith("Đã gửi")) p.emerald else p.coral)
        }
        TextButton(
            onClick = {
                ctx.startActivity(
                    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(android.net.Uri.parse("package:${ctx.packageName}"))
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Mở Thông tin ứng dụng (Cấp quyền / Cài đặt hạn chế)", color = p.accent, fontSize = 12.5.sp)
        }
    }
}
