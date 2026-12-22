package com.postlain.finance

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.os.*
import android.service.quicksettings.TileService
import android.service.notification.*
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.*
import java.time.LocalDate

fun quick(ctx:Context,kind:String)=Intent(ctx,MainActivity::class.java)
    .setAction("finance."+kind).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
fun shortcut(ctx:Context,kind:String)=PendingIntent.getActivity(ctx,kind.hashCode(),quick(ctx,kind),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
class QuickWidget:AppWidgetProvider(){
    override fun onAppWidgetOptionsChanged(c:Context,m:AppWidgetManager,id:Int,opts:Bundle)=onUpdate(c,m,intArrayOf(id))
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){
        for(id in ids){
            val v=RemoteViews(c.packageName,R.layout.entry)
            v.setViewVisibility(R.id.inflow,if(m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) in 1..89)View.GONE else View.VISIBLE)
            val tall=m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)>=90
            v.setViewVisibility(R.id.more,if(tall) View.VISIBLE else View.GONE)
            mapOf(R.id.outflow to "spend",R.id.inflow to "earn",R.id.food to "food",R.id.ride to "ride").forEach { (key,n)->
                v.setOnClickPendingIntent(key,shortcut(c,n))
            }
            m.updateAppWidget(id,v)
        }
    }
}
class QuickTile:TileService(){
    override fun onClick(){
        if(Build.VERSION.SDK_INT>=34) startActivityAndCollapse(shortcut(this,"spend"))
        else startActivityAndCollapse(quick(this,"spend"))
    }
}
val banks=mapOf("com.mservice.momotransfer" to "MoMo","com.mbmobile" to "MB",
    "com.VCB" to "Vietcombank","vn.com.techcombank.bb.app" to "Techcombank","com.vnpay.bidv" to "BIDV")
class BankListener:NotificationListenerService(){
    private val io=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    override fun onDestroy(){ io.cancel();super.onDestroy() }
    override fun onNotificationPosted(n:StatusBarNotification){
        val name=banks[n.packageName]?:return
        val raw=n.notification.extras?.getCharSequence("android.text")?.toString()?.take(500)?:return
        if(Regex("(?i)otp|xác thực|mã bảo mật|verification|pin|password|mật khẩu").containsMatchIn(raw))return
        val found=Regex("""(?i)([+-]|giảm|tăng|trừ|nhận)\s*([0-9][0-9.,]*)\s*(?:đ|vnd|₫)""").find(raw)?:return
        val amount=parseAmount(found.groupValues[2])?:return
        val income=found.groupValues[1].lowercase() in listOf("+","tăng","nhận")
        io.launch { runCatching {Store(applicationContext).hint(json("account" to name,"value" to amount,
            "date" to today(),"kind" to if(income)"income" else "expense","key" to (n.key.hashCode().toString()+"-"+n.postTime))) } }
    }
}
fun parseAmount(text:String):Long? {
    if(text.length>120)return null
    val lower=text.lowercase().trim()
    val compact=Regex("""(?<![\d.,])(\d{1,12})(?:[,.](\d{1,3}))?\s*(triệu|tr|nghìn|ngàn|k)(\d{0,3})(?![\p{L}\d])""").find(lower)
    if(compact!=null){
        val (_,whole,dec,unit,tail)=compact.groupValues
        val scale=if(unit.startsWith("tr"))6 else 3
        if(dec.isNotEmpty() && tail.isNotEmpty())return null
        return (whole+(dec+tail).padEnd(scale,'0')).toLongOrNull()?.takeIf{it in 1..1000000000000L}
    }
    val clean=lower.replace(Regex("""(?i)\s*(vnd|đ|₫)$"""),"")
    val expr=clean.replace(" ","").replace('×','*').replace('÷','/')
    if(expr.matches(Regex("""\d{1,12}([+*/-]\d{1,12})+"""))){
        return runCatching {
            val nums=expr.split('+','-','*','/').map{it.toBigDecimal()}
            var term=nums.first()
            var sum=java.math.BigDecimal.ZERO
            expr.filterNot{it.isDigit()}.forEachIndexed{i,op->
                val x=nums[i+1]
                when(op){
                    '*'->term*=x
                    '/'->term=term.divide(x,java.math.MathContext.DECIMAL128)
                    else->{sum+=term;term=if(op=='+')x else -x}
                }
            }
            (sum+term).longValueExact().takeIf{it in 1..1000000000000L}
        }.getOrNull()
    }
    if(clean.matches(Regex("""\d{1,3}([., ]\d{3})+|\d+""")))
        return clean.filter{it.isDigit()}.toLongOrNull()?.takeIf{it in 1..1000000000000L}
    if(clean.matches(Regex("""\d{1,12}(\s*[+-]\s*\d{1,12})+""")))
        return Regex("""[+-]?\d+""").findAll(clean.replace(" ","")).sumOf{it.value.toLong()}.takeIf{it in 1..1000000000000L}
    return null
}
fun categoryFor(text:String)=mapOf("Ăn uống" to "cơm|ăn|cafe|cà phê|đi chợ|phở",
    "Đi lại" to "xăng|xe|grab|taxi","Tiền nhà" to "tiền nhà|thuê nhà","Thưởng" to "thưởng",
    "Mua sắm" to "mua|shopee").entries.firstOrNull {Regex(it.value).containsMatchIn(text.lowercase())}?.key

