package com.postlain.finance

import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.util.zip.*
import java.io.OutputStream
import org.json.JSONObject
import kotlinx.coroutines.*

private val fields=listOf("date","kind","account","to","category","value","by","note")
private val headers=listOf("Ngày","Loại","Ví","Ví nhận","Danh mục","Số tiền","Người ghi","Ghi chú")
private fun cells(t:JSONObject)=fields.map{if(t.isNull(it))"" else t.optString(it)}
private fun xlsx(out:OutputStream,rows:List<JSONObject>){
    ZipOutputStream(out).use{z->
        fun emit(s:String)=z.write(s.toByteArray())
        fun part(n:String,s:String){z.putNextEntry(ZipEntry(n));emit(s)}
        val doc="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        val sheet="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        fun rel(t:String,path:String)="""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="$doc/$t" Target="$path"/></Relationships>"""
        part("[Content_Types].xml","""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""")
        part("_rels/.rels",rel("officeDocument","xl/workbook.xml"))
        part("xl/workbook.xml","""<workbook xmlns="$sheet" xmlns:r="$doc"><sheets><sheet name="Finance" sheetId="1" r:id="rId1"/></sheets></workbook>""")
        part("xl/_rels/workbook.xml.rels",rel("worksheet","worksheets/sheet1.xml"))
        part("xl/worksheets/sheet1.xml","""<worksheet xmlns="$sheet"><sheetData>""")
        fun row(values:List<String>){
            emit("<row>")
            values.forEachIndexed{i,v->
                if(i==5 && v.toLongOrNull()!=null)emit("<c><v>$v</v></c>")
                else emit("""<c t="inlineStr"><is><t>"""+android.text.TextUtils.htmlEncode(v.filter{it>=' '})+"</t></is></c>")
            }
            emit("</row>")
        }
        row(headers)
        rows.forEach{row(cells(it))}
        emit("</sheetData></worksheet>")
    }
}
private fun pdf(out:OutputStream,rows:List<JSONObject>,title:String){
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val doc=PdfDocument()
    try{
        for(i in 0..(rows.size-1).coerceAtLeast(0)/30){
            val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create())
            val c=page.canvas
            paint.textSize=17f
            paint.color=0xff155e43.toInt()
            c.drawText("POSTLAIN LIFE  /  "+title,26f,42f,paint)
            paint.textSize=11f
            paint.color=0xff121518.toInt()
            c.drawText("Ngày                  Loại                  Ví                        Danh mục                              Số tiền",26f,80f,paint)
            rows.subList(i*30,minOf(rows.size,i*30+30)).forEachIndexed{index,t->
                val y=106f+index*23f
                listOf("date","kind","account","category").forEachIndexed{j,k->
                    val x=listOf(26f,110f,190f,290f,430f)
                    c.save()
                    c.clipRect(x[j],y-15,x[j+1]-4,y+6)
                    c.drawText(t.optString(k),x[j],y,paint)
                    c.restore()
                }
                val value=cash(t.optLong("value"))
                c.drawText(value,568-paint.measureText(value),y,paint)
            }
            c.drawText("Trang "+(i+1)+"  /  "+rows.size+" giao dịch",26f,816f,paint)
            doc.finishPage(page)
        }
        doc.writeTo(out)
    }finally{doc.close()}
}
@Composable fun ExportFiles(rows:List<JSONObject>,title:String){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var status by remember{mutableStateOf("")}
    fun save(uri:android.net.Uri?,excel:Boolean){
        if(uri==null)return
        status="Đang xuất…"
        scope.launch{
            status=withContext(Dispatchers.IO){
                runCatching{
                    requireNotNull(ctx.contentResolver.openOutputStream(uri)).use{out->if(excel)xlsx(out,rows)else pdf(out,rows,title)}
                    "Đã xuất "+rows.size+" giao dịch"
                }.getOrDefault("Không thể ghi tệp")
            }
        }
    }
    val book=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")){save(it,true)}
    val print=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){save(it,false)}
    val backup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri==null)return@rememberLauncherForActivityResult
        status="Đang sao lưu…"
        scope.launch{
            status=withContext(Dispatchers.IO){
                runCatching{
                    val data=Store(ctx).exportBackup()
                    requireNotNull(ctx.contentResolver.openOutputStream(uri)).bufferedWriter().use{it.write(data.toString(2))}
                    "Đã sao lưu JSON"
                }.getOrDefault("Không sao lưu được")
            }
        }
    }
    Row{
        TextButton(onClick={book.launch("Postlain-$title.xlsx")}){Text("Xuất Excel")}
        TextButton(onClick={print.launch("Postlain-$title.pdf")}){Text("Xuất PDF")}
        TextButton(onClick={backup.launch("Postlain-backup-$title.json")}){Text("Sao lưu JSON")}
    }
    if(status.isNotEmpty())Text(status)
}
