package com.postlain.finance

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.UUID
import javax.crypto.*
import javax.crypto.spec.*

fun json(vararg fields: Pair<String,Any>) = JSONObject().apply {
    fields.forEach { put(it.first,it.second) }
}
class ApiError(val status:Int, val reason:String): Exception(reason)

class Store(context:Context) {
    private val ctx=context.applicationContext
    private val vault=Vault.get(ctx)
    private val prefs=ctx.getSharedPreferences("vault",Context.MODE_PRIVATE)
    companion object {
        // Split disk vs network locks so BankListener and UI reads never stall on HTTP uploads/sync.
        val lock=Any()
        val netLock=Any()
    }
    fun hint(item:JSONObject?=null,remove:String="") = synchronized(lock){
        val s=read()
        if(s.has("session")){
            val list=s.optJSONArray("hints").rows().filter {it.optString("key")!=remove}.toMutableList()
            if(item!=null && s.optBoolean("listen", true) && list.none{it.optString("key")==item.optString("key")}) list.add(item)
            save(s.put("hints",JSONArray(list.takeLast(30))))
        }
    }
    fun listen(on:Boolean) = synchronized(lock) {
        val s=read().put("listen",on)
        if(!on)s.remove("hints")
        save(s)
    }
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey("finance",null) as? SecretKey ?:
            KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder("finance",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
            }.generateKey()
    }
    fun read():JSONObject = synchronized(lock) {
        val prior=vault.load()
        val data=prior?:prefs.getString("state",null)?.let{Base64.decode(it,Base64.NO_WRAP)}?:return@synchronized JSONObject()
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data,0,12))
        val result=JSONObject(String(cipher.doFinal(data,12,data.size-12),Charsets.UTF_8))
        if(prior==null){
            vault.put(data)
            check(vault.load()?.contentEquals(data)==true)
        }
        if(prefs.contains("state"))prefs.edit().remove("state").commit()
        result
    }
    private fun save(s:JSONObject) = synchronized(lock) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        val bytes=cipher.iv+cipher.doFinal(s.toString().toByteArray())
        vault.put(bytes)
    }
    private fun proof(login:String,password:String):String {
        val spec=PBEKeySpec(password.toCharArray(),("postlain-finance-v1/"+login).toByteArray(),600000,256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
            .encoded.joinToString("") { "%02x".format(it.toInt() and 255) } } finally { spec.clearPassword() }
    }
    private fun baseUrl():String = BuildConfig.API_BASE_URL.trimEnd('/')
    private fun api(path:String,s:JSONObject,body:JSONObject?=null):JSONObject {
        val c=URL(baseUrl()+"/"+path.trimStart('/')).openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects=false
            c.connectTimeout=4500
            c.readTimeout=if(path in listOf("document-upload","document-read"))60000 else 9000
            if(s.has("session")) c.setRequestProperty("Authorization","Bearer "+s.getString("session"))
            if(body!=null) {
                c.requestMethod="POST"
                c.doOutput=true
                c.setRequestProperty("Content-Type","application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code=c.responseCode
            if(code!=200) {
                val reason=runCatching { JSONObject(c.errorStream.bufferedReader().use { it.readText() }).optString("error") }.getOrDefault("")
                throw ApiError(code,reason)
            }
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }
    fun login(name:String,password:String,next:String="") = synchronized(netLock) {
        val old=read()
        require(old.optString("login",name)==name || !old.has("session"))
        val b=json("login" to name,"proof" to proof(name,password))
        if(next.isNotEmpty()) b.put("next",proof(name,next))
        val result=api(if(next.isEmpty()) "login" else "password",JSONObject(),b)
        synchronized(lock){
            val s=if(old.optString("login")==name) old else JSONObject()
            save(s.put("session",result.getString("session")).put("login",name))
        }
        sync()
    }
    fun uploadDocument(scope:String,bytes:ByteArray,mime:String)=api("document-upload",read(),json("scope" to scope,"mime" to mime,"content" to Base64.encodeToString(bytes,Base64.NO_WRAP))).getString("attachment")
    fun getDocument(scope:String,id:String)=Base64.decode(api("document-read",read(),json("scope" to scope,"attachment" to id)).getString("content"),Base64.NO_WRAP)
    fun revoke() = synchronized(netLock) { api("revoke",read(),JSONObject()); Unit }
    fun logout() = synchronized(netLock) {
        val s=read()
        check((s.optJSONArray("queue")?.length()?:0)==0)
        try { api("logout",s,JSONObject()) } catch(e:ApiError){ if(e.status!=401) throw e }
        save(JSONObject())
    }
    // v2 API helpers (safe fallback when talking to an older server)
    fun ackAlert(id:String,fingerprint:String,action:String,minutes:Int=120):Boolean = runCatching {
        api("v2/alerts/$id/ack",read(),json("action" to action,"fingerprint" to fingerprint,"minutes" to minutes)).optBoolean("ok")
    }.getOrDefault(false)
    fun exportBackup():JSONObject = api("v2/export",read())
    fun fetchTrash():JSONObject = runCatching { api("v2/trash",read()) }.getOrElse {
        val d=read().optJSONObject("data")?:JSONObject()
        json(
            "shared" to json("entries" to (d.optJSONObject("shared")?.optJSONArray("trash")?:JSONArray()),"records" to (d.optJSONObject("shared")?.optJSONArray("recordTrash")?:JSONArray())),
            "personal" to json("entries" to (d.optJSONObject("personal")?.optJSONArray("trash")?:JSONArray()),"records" to (d.optJSONObject("personal")?.optJSONArray("recordTrash")?:JSONArray()))
        )
    }
    private fun schedule() {
        val req=OneTimeWorkRequestBuilder<Upload>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("outbox",ExistingWorkPolicy.APPEND_OR_REPLACE,req)
    }
    fun send(b:JSONObject) = synchronized(netLock) {
        val s=read()
        val scope=b.optString("scope","shared")
        val base=s.getJSONObject("data").getJSONObject("versions").getInt(scope)
        b.put("scope",scope).put("nonce",UUID.randomUUID().toString()).put("base",base)
        if(b.getString("op") in listOf("put","record") && !b.has("id")){
            synchronized(lock){
                val q=s.optJSONArray("queue")?:JSONArray()
                save(s.put("queue",q.put(b)))
            }
            schedule()
        } else {
            check((s.optJSONArray("queue")?.length()?:0)==0)
            api("write",s,b)
        }
        sync()
    }
    fun poll(snapshot:JSONObject):JSONObject? {
        val prior=snapshot.optJSONObject("data")?:return null
        val versions=prior.optJSONObject("versions")?:return null
        val cursor=prior.optString("today")+":"+versions.optInt("shared")+":"+versions.optInt("personal")
        val next=api("sync?snapshot=1"+if(prior.has("advice"))"&since="+cursor else "",snapshot)
        if(next.optBoolean("unchanged"))return null
        return synchronized(lock){
            val current=read()
            if(current.optString("session")!=snapshot.optString("session") ||
                current.optJSONObject("data")?.optJSONObject("versions").toString()!=versions.toString())return@synchronized null
            save(current.put("data",next))
            current
        }
    }
    fun sync():Unit = synchronized(netLock) {
        val s=read()
        if(!s.has("session")) return@synchronized
        val q=s.optJSONArray("queue")?:JSONArray()
        fun refresh():JSONObject {
            val prior=s.optJSONObject("data")
            val versions=prior?.optJSONObject("versions")
            val cursor=if(prior!=null && prior.has("advice") && versions!=null) "&since="+prior.optString("today")+":"+versions.optInt("shared")+":"+versions.optInt("personal") else ""
            val data=api("sync?snapshot=1"+cursor,s)
            if(data.optBoolean("unchanged") && prior!=null) return prior
            synchronized(lock){
                val fresh=read()
                if(fresh.optString("session")==s.optString("session")){
                    fresh.put("data",data)
                    save(fresh)
                    s.put("data",data)
                }
            }
            return data
        }
        while(q.length()>0){
            val row=q.getJSONObject(0)
            // Retry the exact body first. Rebase only an uncommitted insertion.
            try { api("write",s,row) } catch(e:ApiError){
                if(e.reason!="refresh_required") throw e
                val version=refresh().getJSONObject("versions").getInt(row.getString("scope"))
                row.put("base",version)
                save(s)
                api("write",s,row)
            }
            q.remove(0)
            save(s)
        }
        refresh()
        Unit
    }
}
class Upload(ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
    override suspend fun doWork():Result=withContext(Dispatchers.IO){
        try { Store(applicationContext).sync(); Result.success() }
        catch(e:ApiError){ if(e.status==401 || e.status==400) Result.failure() else Result.retry() }
        catch(e:Exception){ Result.retry() }
    }
}
