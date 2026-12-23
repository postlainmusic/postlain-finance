package com.postlain.finance

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL

@RunWith(AndroidJUnit4::class)
class OfflineTest {
    @Test fun amounts(){
        val release=json("package" to Updates.APP,"versionCode" to 12,"size" to 2000,"sha256" to "a".repeat(64))
        check(Updates.eligible(release,11L))
        check(!Updates.eligible(release,12L))
        check(!Updates.eligible(release.put("package","other"),11L))
        check(parseAmount("Đổ xăng 70k riêng")==70000L)
        check(parseAmount("tiền nhà 4tr5")==4500000L)
        check(parseAmount("1.234.000 ₫")==1234000L)
        check(parseAmount("50000+30000-10000")==70000L)
        check(parseAmount("0")==null)
        check(parseAmount("50000+20000*3/2")==80000L)
        check(parseAmount("1/0")==null)
        check(parseAmount("1/2")==null)
        check(categoryFor("cơm trưa 45k")=="Ăn uống")
        check(Reminders.quiet(23,22,7))
        check(Reminders.quiet(6,22,7))
        check(!Reminders.quiet(12,22,7))
        check(spaces.size==11)
        check(banks.size>=14)
        check(parseBankNotification("com.VCB","Mã OTP của bạn là 123456 -100000 đ",null,"k1",1000L)==null)
        check(parseBankNotification("com.VCB","Biến động -500.000 đ",null,"k2",1000L)?.optLong("value")==500000L)
        check(parseBankNotification("com.mservice.momotransfer","Số tiền 50.000 đ, kèm lời nhắn: \"NGO PHUC chuyen tien\".",null,"k3",2000L,"Nhận tiền chuyển khoản từ NGO PHUC").let{it?.optLong("value")==50000L && it.optString("kind")=="income"})
        check(parseSmartCapture("phở 45k hôm qua momo riêng").let{it.mode=="tx" && it.amount==45000L && it.scope=="personal" && it.wallet=="MoMo"})
        check(parseSmartCapture("uống nước 8h").let{it.mode=="life" && it.domain=="health" && it.time=="08:00"})
        check(parseSmartCapture("tăng ca thứ 3").let{it.mode=="life" && it.domain=="career"})
    }
    @Test fun lostResponseAndRestart(){
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch(MainActivity::class.java).use { it.onActivity { a -> check(!a.isFinishing) } }
        val a=Store(ctx)
        a.login("husband","x")
        check(a.read().getJSONObject("data").getString("by")=="A")
        val row=json("op" to "put","scope" to "shared","value" to 45230,"kind" to "expense","date" to "2026-01-01","category" to "Offline test")
        check(runCatching {a.send(row)}.isFailure)
        val restarted=Store(ctx)
        check(restarted.read().getJSONArray("queue").length()==1)
        val vault=Vault.get(ctx)
        synchronized(Store.lock){
        val bytes=vault.load()!!
        val encrypted=android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP)
        check(ctx.getSharedPreferences("vault",0).edit().putString("state",encrypted).commit())
        vault.writableDatabase.execSQL("DELETE FROM vault")
        check(Store(ctx).read().getJSONArray("queue").length()==1)
        check(!ctx.getSharedPreferences("vault",0).contains("state"))
        check(vault.load()!!.contentEquals(bytes))
        check(!String(bytes).contains("Offline test"))
        check(encrypted.isNotBlank() && !encrypted.contains("Offline test"))
        }
        URL("http://127.0.0.1:9887/resume").readText()
        restarted.sync()
        check(restarted.read().getJSONArray("queue").length()==0)
        restarted.send(json("op" to "put","scope" to "personal","value" to 31000,"kind" to "expense","date" to "2026-01-01","category" to "Private"))
        restarted.send(json("op" to "record","kind" to "life","domain" to "household","scope" to "shared","name" to "QA shared task","assignee" to "both","value" to 0))
        restarted.send(json("op" to "record","kind" to "life","domain" to "knowledge","scope" to "personal","name" to "QA private note","assignee" to "private","value" to 0))
        restarted.logout()
        restarted.login("wife","7")
        restarted.login("wife","7","test-new")
        restarted.logout()
        check((runCatching {restarted.login("wife","7")}.exceptionOrNull() as? ApiError)?.status==401)
        restarted.login("wife","test-new")
        val b=restarted.read().getJSONObject("data")
        check(b.getJSONObject("personal").getJSONArray("rows").length()==0)
        check(lifeRows(b).any{it.item.optString("name")=="QA shared task"})
        check(lifeRows(b).none{it.item.optString("name")=="QA private note"})
        check(b.has("advice"))
        val entries=b.getJSONObject("shared").getJSONArray("rows")
        check(entries.length()==1 && entries.getJSONObject(0).getLong("value")==45230L)
    }
}
