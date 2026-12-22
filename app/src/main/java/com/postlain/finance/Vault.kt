package com.postlain.finance

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// Keep the AndroidKeyStore envelope intact across upgrades.
class Vault private constructor(ctx:Context):SQLiteOpenHelper(ctx,"finance.db",null,1){
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE vault(id INTEGER PRIMARY KEY CHECK(id=1), envelope BLOB NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){error("Missing vault migration")}
    fun load():ByteArray?=readableDatabase.rawQuery("SELECT length(envelope) FROM vault WHERE id=1",null).use{cursor->
        if(!cursor.moveToFirst())return@use null
        val bytes=ByteArray(cursor.getInt(0))
        var offset=0
        while(offset<bytes.size){
            readableDatabase.rawQuery("SELECT substr(envelope,?,524288) FROM vault WHERE id=1",arrayOf((offset+1).toString())).use{part->
                check(part.moveToFirst())
                val block=part.getBlob(0)
                check(block.isNotEmpty())
                block.copyInto(bytes,offset)
                offset+=block.size
            }
        }
        bytes
    }
    fun put(envelope:ByteArray)=writableDatabase.execSQL("INSERT OR REPLACE INTO vault(id,envelope) VALUES(1,?)",arrayOf(envelope))
    companion object{
        private var instance:Vault?=null
        @Synchronized fun get(ctx:Context)=instance?:Vault(ctx.applicationContext).also{instance=it}
    }
}
