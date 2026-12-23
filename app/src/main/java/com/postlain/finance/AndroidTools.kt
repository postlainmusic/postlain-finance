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
import org.json.JSONObject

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

// 14 major Vietnamese banks & e-wallets
val banks=mapOf(
    "com.mservice.momotransfer" to "MoMo",
    "vn.com.vng.zalopay" to "ZaloPay",
    "com.shopee.vn" to "ShopeePay",
    "com.mbmobile" to "MB",
    "com.VCB" to "Vietcombank",
    "vn.com.techcombank.bb.app" to "Techcombank",
    "com.vnpay.bidv" to "BIDV",
    "com.vietinbank.ipay" to "VietinBank",
    "mobile.acb.com.vn" to "ACB",
    "com.vnpay.vpbankonline" to "VPBank",
    "com.tpb.mb.gprsandroid" to "TPBank",
    "com.sacombank.ewallet" to "Sacombank",
    "com.vnpay.Agribank3g" to "Agribank",
    "xyz.be.cake" to "Cake"
)

private val otpGuardRegex=Regex("(?i)otp|xác thực|mã bảo mật|verification|pin|password|mật khẩu|smartotp|mã đăng nhập")
private val bankAmountRegex=Regex("""(?i)(?:([+-]|giảm|tăng|trừ|nhận|biến động|số tiền|thanh toán|giao dịch|đã chuyển|tiền vào|tiền ra|rút)\s*:?\s*)?([0-9][0-9.,]*)\s*(?:đ|vnd|₫)""")
private val bankIncomeHintRegex=Regex("""(?i)(?:\+|nhận tiền|nhận được|tăng|tiền vào|hoàn tiền|được cộng|chuyển đến|đến từ|nạp tiền thành công)""")
private val bankExpenseHintRegex=Regex("""(?i)(?:thanh toán|trừ|giảm|tiền ra|rút tiền|đã chuyển|chuyển tới|chuyển đến cho|mua hàng|gửi tới)""")

fun parseBankNotification(
    pkg:String,
    text:String?,
    bigText:String?,
    keyHash:String,
    postTime:Long,
    title:String?=null
):JSONObject?{
    val name=banks[pkg]?:return null
    val parts=listOfNotNull(title,bigText,text).map{it.trim()}.filter{it.isNotEmpty()}.distinct()
    if(parts.isEmpty()) return null
    val raw=parts.joinToString(" · ").take(900)
    if(otpGuardRegex.containsMatchIn(raw)) return null
    val found=bankAmountRegex.findAll(raw).firstOrNull{m->
        val num=parseAmount(m.groupValues[2])
        num!=null && num>0L
    }?:return null
    val amount=parseAmount(found.groupValues[2])?:return null
    val marker=found.groupValues[1].lowercase()
    val income=when{
        marker in listOf("+","tăng","nhận","tiền vào") -> true
        marker in listOf("-","giảm","trừ","tiền ra","rút","thanh toán","đã chuyển") -> false
        bankIncomeHintRegex.containsMatchIn(raw) && !Regex("""(?i)thanh toán|đã trừ|rút tiền""").containsMatchIn(title.orEmpty()) -> true
        bankExpenseHintRegex.containsMatchIn(raw) -> false
        else -> false
    }
    val note=(title?.takeIf{it.isNotBlank()} ?: text?.takeIf{it.isNotBlank()} ?: name).take(80)
    return json(
        "account" to name,
        "value" to amount,
        "date" to today(),
        "kind" to if(income)"income" else "expense",
        "note" to note,
        "postTime" to postTime,
        "key" to "$keyHash-$postTime"
    )
}

/**
 * Detects likely internal transfers (e.g., VCB -500k and MoMo +500k within 5 minutes).
 */
fun detectTransferPair(hints:List<JSONObject>, candidate:JSONObject):JSONObject?{
    val value=candidate.optLong("value")
    val kind=candidate.optString("kind")
    val account=candidate.optString("account")
    val ts=candidate.optLong("postTime",0L)
    if(value<=0L || ts<=0L) return null
    return hints.lastOrNull{other->
        other.optLong("value")==value &&
        other.optString("account")!=account &&
        other.optString("kind")!=kind &&
        kotlin.math.abs(ts-other.optLong("postTime",0L))<=300_000L
    }
}

object AppPrefs {
    private const val PREF = "postlain_prefs"
    fun partnerA(ctx: Context): String = ctx.getSharedPreferences(PREF, 0).getString("partner_a", "Anh")?.ifBlank { "Anh" } ?: "Anh"
    fun partnerB(ctx: Context): String = ctx.getSharedPreferences(PREF, 0).getString("partner_b", "Em")?.ifBlank { "Em" } ?: "Em"
    fun setPartnerA(ctx: Context, name: String) = ctx.getSharedPreferences(PREF, 0).edit().putString("partner_a", name.trim().ifBlank { "Anh" }).apply()
    fun setPartnerB(ctx: Context, name: String) = ctx.getSharedPreferences(PREF, 0).edit().putString("partner_b", name.trim().ifBlank { "Em" }).apply()
    fun isBankEnabled(ctx: Context, pkg: String): Boolean = !ctx.getSharedPreferences(PREF, 0).getBoolean("bank_off_$pkg", false)
    fun setBankEnabled(ctx: Context, pkg: String, enabled: Boolean) = ctx.getSharedPreferences(PREF, 0).edit().putBoolean("bank_off_$pkg", !enabled).apply()
    fun autoLockMinutes(ctx: Context): Int = ctx.getSharedPreferences(PREF, 0).getInt("auto_lock_min", 5)
    fun setAutoLockMinutes(ctx: Context, mins: Int) = ctx.getSharedPreferences(PREF, 0).edit().putInt("auto_lock_min", mins).apply()
    fun bioEnabled(ctx: Context): Boolean = ctx.getSharedPreferences(PREF, 0).getBoolean("bio_enabled", true)
    fun setBioEnabled(ctx: Context, on: Boolean) = ctx.getSharedPreferences(PREF, 0).edit().putBoolean("bio_enabled", on).apply()
}

class BankListener:NotificationListenerService(){
    private val io=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    override fun onDestroy(){ io.cancel();super.onDestroy() }
    override fun onNotificationPosted(n:StatusBarNotification){
        if(!AppPrefs.isBankEnabled(applicationContext, n.packageName)) return
        val extras=n.notification.extras?:return
        val title=extras.getCharSequence("android.title")?.toString()
        val text=extras.getCharSequence("android.text")?.toString()
        val bigText=extras.getCharSequence("android.bigText")?.toString()
        val hint=parseBankNotification(n.packageName,text,bigText,n.key.hashCode().toString(),n.postTime,title)?:return
        io.launch {
            runCatching {
                val store=Store(applicationContext)
                val existing=store.read().optJSONArray("hints").rows()
                val pair=detectTransferPair(existing,hint)
                if(pair!=null){
                    val fromAcc=if(hint.optString("kind")=="expense") hint.optString("account") else pair.optString("account")
                    val toAcc=if(hint.optString("kind")=="income") hint.optString("account") else pair.optString("account")
                    hint.put("kind","transfer").put("account",fromAcc).put("to",toAcc).put("pairedTransfer",true)
                }
                store.hint(hint)
            }
        }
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

fun categoryFor(text:String)=mapOf(
    "Ăn uống" to "cơm|ăn|cafe|cà phê|trà sữa|đi chợ|phở|bún|bánh",
    "Đi lại" to "xăng|xe|grab|taxi|be |gửi xe|vé tàu|vé máy bay",
    "Tiền nhà" to "tiền nhà|thuê nhà|điện|nước|internet|wifi",
    "Sức khỏe" to "thuốc|khám|bệnh viện|nha sĩ|gym|chạy",
    "Thưởng" to "thưởng|lương|hoàn tiền",
    "Mua sắm" to "mua|shopee|lazada|tiki|siêu thị"
).entries.firstOrNull {Regex(it.value).containsMatchIn(text.lowercase())}?.key
