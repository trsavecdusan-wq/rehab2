package com.rehab2

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.widget.*
import android.graphics.pdf.PdfRenderer
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.rehab2.settings.L10n

/** Non-exported, one-use handoff from an authenticated workspace. */
class ReportPreviewActivity:com.rehab2.settings.LocalizedActivity() {
    companion object {
        private data class DocumentGrant(val expires:Long,val bytes:ByteArray,val language:String)
        private var grant:DocumentGrant?=null
        @JvmOverloads @Synchronized fun open(c:Context,bytes:ByteArray,displayLanguage:String=L10n.ui(c)) {
            L10n.init(c);L10n.requireLanguage(displayLanguage);require(bytes.size<=8*1024*1024)
            grant=DocumentGrant(android.os.SystemClock.elapsedRealtime()+10000,bytes.copyOf(),displayLanguage)
            c.startActivity(Intent(c,ReportPreviewActivity::class.java))
        }
        @Synchronized private fun consume():DocumentGrant?{val g=grant;grant=null;return g?.takeIf{it.expires>android.os.SystemClock.elapsedRealtime()}}
    }
    private lateinit var displayLanguage:String
    private var bytes:ByteArray?=null;private var renderer:PdfRenderer?=null;private var file:java.io.File?=null;private var page=0
    private var bitmap:android.graphics.Bitmap?=null;private lateinit var image:ImageView;private lateinit var counter:TextView
    private fun t(k:String)=L10n.text("ui.$k",displayLanguage)
    private val save=registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->if(uri!=null)runCatching{contentResolver.openOutputStream(uri,"wt")!!.use{it.write(bytes!!)}}.onFailure{Toast.makeText(this,t("error"),Toast.LENGTH_LONG).show()}}
    override fun onCreate(state:Bundle?){super.onCreate(state);val document=consume()?:run{finish();return};bytes=document.bytes;displayLanguage=document.language;L10n.init(this)
        val padding=com.rehab2.ui.RehabDesign.dp(this,8)
        val root=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;setPadding(padding,padding,padding,padding)
            setBackgroundColor(com.rehab2.ui.RehabDesign.background)
        };setContentView(root)
        fun row(first:String,firstAction:()->Unit,second:String,secondAction:()->Unit){
            val line=LinearLayout(this);root.addView(line)
            val buttons=listOf(first to firstAction,second to secondAction).mapIndexed { index,entry ->
                Button(this).apply{
                    text=t(entry.first);com.rehab2.ui.RehabDesign.button(this)
                    gravity=android.view.Gravity.CENTER;maxLines=3
                    setOnClickListener{entry.second()}
                    line.addView(this,LinearLayout.LayoutParams(0,-2,1f).apply{
                        if(index==0)marginEnd=padding
                        bottomMargin=padding
                    })
                }
            }
            com.rehab2.ui.RehabDesign.bindGroup(line,buttons,18f)
        }
        row("back",{finish()},"savePdf",{save.launch("REHAB.pdf")})
        row("print",{printPdf()},"sharePdf",{sharePdf()})
        counter=TextView(this).apply{textSize=20f;gravity=android.view.Gravity.CENTER;com.rehab2.ui.RehabDesign.text(this)};root.addView(counter)
        image=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER};root.addView(image,LinearLayout.LayoutParams(-1,0,1f))
        val controls=LinearLayout(this);root.addView(controls)
        val previous=Button(this).apply{text="◀";contentDescription=t("previous");com.rehab2.ui.RehabDesign.button(this);gravity=android.view.Gravity.CENTER;setOnClickListener{if(page>0){page--;showPage()}}}
        val next=Button(this).apply{text="▶";contentDescription=t("next");com.rehab2.ui.RehabDesign.button(this);gravity=android.view.Gravity.CENTER;setOnClickListener{if(page+1<(renderer?.pageCount?:0)){page++;showPage()}}}
        controls.addView(previous,LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=padding})
        controls.addView(next,LinearLayout.LayoutParams(0,-2,1f))
        runCatching {file=java.io.File.createTempFile("settings-report-",".pdf",cacheDir).apply{writeBytes(bytes!!)};renderer=PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY));showPage()}.onFailure{Toast.makeText(this,t("error"),Toast.LENGTH_LONG).show();finish()}
    }
    private fun showPage(){val r=renderer?:return;r.openPage(page).use{p->val next=android.graphics.Bitmap.createBitmap(800,1132,android.graphics.Bitmap.Config.ARGB_8888);next.eraseColor(android.graphics.Color.WHITE);p.render(next,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);image.setImageBitmap(next);bitmap?.recycle();bitmap=next;counter.text=L10n.number(page+1,displayLanguage)+" / "+L10n.number(r.pageCount,displayLanguage)}}
    private fun sharePdf(){val content=bytes?:return
        androidx.appcompat.app.AlertDialog.Builder(this).setMessage(t("sharePdfHelp")).setPositiveButton(t("confirm")){_,_->runCatching{
            val directory=java.io.File(cacheDir,"reviewed_reports").apply{check(isDirectory||mkdirs())}
            val cutoff=System.currentTimeMillis()-24*60*60*1000L
            directory.listFiles()?.filter{it.isFile&&it.name.startsWith("REHAB-")&&it.lastModified()<cutoff}?.forEach{it.delete()}
            val document=java.io.File.createTempFile("REHAB-",".pdf",directory).apply{writeBytes(content)}
            val uri=androidx.core.content.FileProvider.getUriForFile(this,packageName+".fileprovider",document)
            val intent=Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);putExtra(Intent.EXTRA_SUBJECT,t("report"));clipData=android.content.ClipData.newRawUri("REHAB",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
            startActivity(Intent.createChooser(intent,t("sharePdf")))
        }.onFailure{Toast.makeText(this,t("error"),Toast.LENGTH_LONG).show()}}.setNegativeButton(t("cancel"),null).show()
    }
    private fun printPdf(){val content=bytes?:return
        val adapter=object:android.print.PrintDocumentAdapter(){
            override fun onLayout(old:android.print.PrintAttributes?,new:android.print.PrintAttributes?,signal:android.os.CancellationSignal?,callback:LayoutResultCallback?,extras:Bundle?){if(signal?.isCanceled==true)callback?.onLayoutCancelled() else callback?.onLayoutFinished(android.print.PrintDocumentInfo.Builder("REHAB.pdf").setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(renderer?.pageCount?:android.print.PrintDocumentInfo.PAGE_COUNT_UNKNOWN).build(),true)}
            override fun onWrite(pages:Array<android.print.PageRange>?,destination:ParcelFileDescriptor?,signal:android.os.CancellationSignal?,callback:WriteResultCallback?){if(signal?.isCanceled==true){callback?.onWriteCancelled();return};runCatching{java.io.FileOutputStream(destination!!.fileDescriptor).use{it.write(content)}}.onSuccess{callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))}.onFailure{callback?.onWriteFailed(t("error"))}}
        };(getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager).print("REHAB",adapter,android.print.PrintAttributes.Builder().setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4).build())
    }
    override fun onDestroy(){renderer?.close();renderer=null;bitmap?.recycle();file?.delete();bytes=null;super.onDestroy()}
}
