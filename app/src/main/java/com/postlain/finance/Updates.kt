package com.postlain.finance

import android.app.Activity
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object Updates {
    const val HOST="https://finance.postlain.com"
    const val APP="com.postlain.finance.family"
    var status by mutableStateOf("")
    var needPermission by mutableStateOf(false)
    var running by mutableStateOf(false)
    fun eligible(info:JSONObject,installed:Long):Boolean =
        info.optString("package")==APP && info.optLong("versionCode")>installed &&
        info.optLong("size") in 1..150000000L && info.optString("sha256").matches(Regex("[0-9a-f]{64}"))

    private fun connection(path:String):HttpURLConnection{
        val c=URL(HOST+path).openConnection() as HttpURLConnection
        c.instanceFollowRedirects=false
        c.useCaches=false
        c.connectTimeout=10000
        c.readTimeout=30000
        if(c.responseCode!=200){c.disconnect(); error("HTTP")}
        return c
    }
    private fun version(pkg:android.content.pm.PackageInfo)=if(Build.VERSION.SDK_INT>=28)pkg.longVersionCode else pkg.versionCode.toLong()
    fun checkNow(a:MainActivity,force:Boolean=false){
        if(running || a.packageName!=APP || (a.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0)return
        val prefs=a.getSharedPreferences("updates",Context.MODE_PRIVATE)
        if(!force && System.currentTimeMillis()-prefs.getLong("checked",0) in 0L..1800000L)return
        running=true
        status="Đang kiểm tra phiên bản…"
        a.lifecycleScope.launch {
            try {
                val info=withContext(Dispatchers.IO){
                    val c=connection("/latest.json")
                    try {JSONObject(c.inputStream.bufferedReader().use{it.readText()})}finally{c.disconnect()}
                }
                val pm=a.packageManager
                val current=pm.getPackageInfo(APP,PackageManager.GET_SIGNATURES)
                require(info.getString("package")==APP)
                if(info.getLong("versionCode")<=version(current)){
                    prefs.edit().putLong("checked",System.currentTimeMillis()).apply()
                    status="Đang dùng bản mới nhất · "+current.versionName
                    return@launch
                }
                require(eligible(info,version(current)))
                if(!pm.canRequestPackageInstalls()){
                    needPermission=true
                    status="Có bản mới. Cho phép POSTLAIN Life cập nhật ứng dụng."
                    return@launch
                }
                needPermission=false
                status="Đang tải bản "+info.getString("version")
                val file=File(a.cacheDir,"latest.apk")
                try {
                    withContext(Dispatchers.IO){
                        val c=connection("/download")
                        val md=MessageDigest.getInstance("SHA-256")
                        try {
                            c.inputStream.use{input->file.outputStream().use{out->
                                val bytes=ByteArray(65536)
                                var n=0L
                                while(true){
                                    val len=input.read(bytes)
                                    if(len<0)break
                                    n+=len
                                    require(n<=info.getLong("size"))
                                    md.update(bytes,0,len)
                                    out.write(bytes,0,len)
                                }
                                require(n==info.getLong("size"))
                            }}
                        }finally{c.disconnect()}
                        require(md.digest().joinToString(""){"%02x".format(it.toInt() and 255)}==info.getString("sha256"))
                        val target=requireNotNull(pm.getPackageArchiveInfo(file.path,PackageManager.GET_SIGNATURES))
                        require(target.packageName==APP && version(target)==info.getLong("versionCode"))
                        val sig=requireNotNull(current.signatures)
                        require(sig.isNotEmpty() && sig.contentEquals(target.signatures))
                    }
                    while(a.hasWindowFocus() && a.writing()){delay(1000)}
                    if(!a.hasWindowFocus()){
                        status="Kiểm tra lại khi đã lưu xong."
                        return@launch
                    }
                    status="Đang cập nhật…"
                    withContext(Dispatchers.IO){
                        val installer=pm.packageInstaller
                        val opts=PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                        opts.setAppPackageName(APP)
                        opts.setSize(file.length())
                        if(Build.VERSION.SDK_INT>=31)opts.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                        val id=installer.createSession(opts)
                        try {
                            installer.openSession(id).use{session->
                                session.openWrite("base.apk",0,file.length()).use{out->file.inputStream().use{it.copyTo(out)};session.fsync(out)}
                                val flags=PendingIntent.FLAG_UPDATE_CURRENT or (if(Build.VERSION.SDK_INT>=31)PendingIntent.FLAG_MUTABLE else 0)
                                val intent=PendingIntent.getBroadcast(a,id,Intent(a,UpdateResult::class.java),flags)
                                session.commit(intent.intentSender)
                            }
                        }catch(e:Exception){installer.abandonSession(id);throw e}
                    }
                    prefs.edit().putLong("checked",System.currentTimeMillis()).apply()
                }finally{file.delete()}
            }catch(e:Exception){status="Chưa thể cập nhật. Kiểm tra mạng và thử lại."}
            finally{running=false}
        }
    }
}
class UpdateResult:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        when(i.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE)){
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                Updates.status="Xác nhận cài đặt trên Android."
                i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let{confirm->
                    runCatching{c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Updates.status="Đã cập nhật"
            else -> Updates.status="Chưa cập nhật. Có thể thử lại trong Cài đặt."
        }
    }
}
@Composable fun UpdateSettings(){
    val ctx=LocalContext.current as? MainActivity ?: return
    OutlinedButton(onClick={Updates.checkNow(ctx,true)},enabled=!Updates.running){Text("Kiểm tra cập nhật")}
    if(Updates.status.isNotEmpty())Text(Updates.status)
    if(Updates.needPermission) TextButton(onClick={
        runCatching{ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+ctx.packageName)))}
    }){Text("Cho phép cập nhật")}
}
