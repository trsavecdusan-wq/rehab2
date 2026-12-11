package com.rehab2.settings

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Shared A4 renderer: Android font fallback, Unicode layout, bounded pages, no translation of source text. */
object ReportDocument {
    fun validateLanguages(language:String,secondary:String?) {
        L10n.requireLanguage(language)
        secondary?.let{L10n.requireLanguage(it);require(it!=language){"DUPLICATE_DOCUMENT_LANGUAGE"}}
    }
    data class Paragraph(val text:String,val size:Float=11f,val bold:Boolean=false,val group:String="")
    private data class Part(val layout:StaticLayout,val top:Int,val bottom:Int,val y:Float)
    @Suppress("DEPRECATION") fun pdf(paragraphs:List<Paragraph>,language:String,secondary:String?=null):ByteArray {
        validateLanguages(language,secondary)
        require(paragraphs.size<=2000&&paragraphs.sumOf{it.text.length}<=250000)
        val layouts=paragraphs.map{p->require(p.size in 8f..30f)
            val paint=TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{textSize=p.size;color=Color.DKGRAY;typeface=if(p.bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT}
            StaticLayout(p.text,paint,523,Layout.Alignment.ALIGN_NORMAL,1.25f,0f,false)
        }
        val pages=mutableListOf<MutableList<Part>>(mutableListOf());var y=40f
        fun groupHeight(start:Int):Float {
            var end=start;var height=0f
            while(end<paragraphs.size&&paragraphs[end].group==paragraphs[start].group){height+=layouts[end].height+9f;end++}
            return height-9f
        }
        for((index,p) in paragraphs.withIndex()){
            val layout=layouts[index]
            // A bounded activity/detail group stays together. Oversized groups still
            // split normally, so arbitrary source notes can never loop or disappear.
            var keepHeight=0f
            if(p.group.isNotEmpty()&&(index==0||paragraphs[index-1].group!=p.group)){
                keepHeight=groupHeight(index)
            }
            if(p.bold&&index+1<layouts.size){
                val next=layouts[index+1]
                var headingHeight=layout.height+9f+next.getLineBottom(minOf(1,next.lineCount-1))
                // A section heading must follow the same keep-together decision
                // as the bounded record immediately after it. Otherwise its first
                // lines fit here, but the entire record moves to the next page.
                if(p.group.isEmpty()&&paragraphs[index+1].group.isNotEmpty()){
                    val withRecord=layout.height+9f+groupHeight(index+1)
                    if(withRecord<=740f)headingHeight=withRecord
                }
                if(keepHeight==0f||keepHeight>740f)keepHeight=headingHeight
            }
            if(keepHeight in 1f..740f&&y+keepHeight>780f&&pages.last().isNotEmpty()){pages.add(mutableListOf());y=40f}
            var line=0
            while(line<layout.lineCount){if(y+layout.getLineBottom(line)-layout.getLineTop(line)>780f){pages.add(mutableListOf());y=40f};require(pages.size<=200)
                val start=line;val top=layout.getLineTop(start)
                while(line<layout.lineCount&&y+layout.getLineBottom(line)-top<=780f)line++
                check(line>start);val bottom=layout.getLineBottom(line-1);pages.last().add(Part(layout,top,bottom,y));y+=bottom-top
            };y+=9f
        }
        val doc=PdfDocument();val output=java.io.ByteArrayOutputStream()
        try {pages.forEachIndexed{i,parts->val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create())
            for(part in parts){page.canvas.save();page.canvas.clipRect(36f,part.y,559f,part.y+part.bottom-part.top);page.canvas.translate(36f,part.y-part.top);part.layout.draw(page.canvas);page.canvas.restore()}
            val footer=L10n.text("ui.reportPage",language)+(secondary?.let{" / "+L10n.text("ui.reportPage",it)}?:"")+" "+L10n.number(i+1,language)+" / "+L10n.number(pages.size,language)
            page.canvas.drawText(footer,36f,813f,TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{textSize=10f;color=Color.GRAY});doc.finishPage(page)}
            doc.writeTo(output);return output.toByteArray()
        }finally{doc.close()}
    }
    fun label(key:String,language:String,secondary:String?=null)=L10n.text(key,language)+(secondary?.let{" / "+L10n.text(key,it)}?:"")
}
