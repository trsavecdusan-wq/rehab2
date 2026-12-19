package com.rehab2.rehabilitation

import java.util.Locale
import kotlin.math.abs

/** Local closed vocabulary. A dark printed label below a motif can suggest an
 * existing meaning, never populate a field or change a catalogue by itself. */
object SheetCaption {
    class Shape internal constructor(val aspect:Double,internal val cells:IntArray)
    private const val COLS=40
    private const val ROWS=10
    fun sample(w:Int,h:Int,pixels:IntArray):Shape? {
        require(w in 1..768 && h in 1..224 && pixels.size==w*h)
        fun ink(x:Int,y:Int):Boolean{
            val p=pixels[y*w+x]
            return p ushr 24>=128 && maxOf(p ushr 16 and 255,p ushr 8 and 255,p and 255)<145
        }
        // Split on complete blank rows. Short gaps keep diacritics on the same line.
        var last=-1;var first=-1;var gap=0
        for(y in h-1 downTo 0){
            if((0 until w).any{ink(it,y)}){
                if(last<0)last=y
                first=y;gap=0
            }else if(last>=0 && ++gap>2)break
        }
        val height=last-first+1
        if(height !in 8..64)return null
        var left=w;var right=-1;var area=0;var splits=0;var inside=false
        for(x in 0 until w){
            val before=area
            for(y in first..last)if(ink(x,y))area++
            if(area>before){
                if(!inside)splits++
                inside=true;left=minOf(left,x);right=x
            }else inside=false
        }
        val width=right-left+1
        if(width<14 || splits<2 || area*10 !in width*height..7*width*height)return null
        val aspect=width.toDouble()/height
        if(aspect !in 1.1..26.0)return null
        val grid=IntArray(COLS*ROWS)
        for(y in 0 until ROWS)for(x in 0 until COLS){
            val x0=left+x*width/COLS
            val x1=left+((x+1)*width+COLS-1)/COLS
            val y0=first+y*height/ROWS
            val y1=first+((y+1)*height+ROWS-1)/ROWS
            var dark=0
            for(j in y0 until y1)for(i in x0 until x1)if(ink(i,j))dark++
            grid[y*COLS+x]=100*dark/((y1-y0)*(x1-x0))
        }
        return Shape(aspect,grid)
    }
    fun hints(crop:Shape,labels:List<List<String>>,render:(String)->Shape?):List<Int>{
        if(labels.size>2048)return emptyList()
        val byText=linkedMapOf<String,MutableSet<Int>>()
        for((i,pair) in labels.withIndex())for(raw in pair.take(2)){
            val text=raw.trim()
            if(text.length !in 2..32 || text.any{it.isISOControl()})continue
            for(key in listOf(text,text.uppercase(Locale.ROOT)))byText.getOrPut(key){mutableSetOf()}.add(i)
            if(byText.size>4096)return emptyList()
        }
        val scores=mutableMapOf<Int,Int>()
        for((key,indices) in byText){
            val ref=render(key)?:continue
            val ratio=abs(1.0-crop.aspect/ref.aspect)
            if(ratio>0.16)continue
            val score=crop.cells.indices.sumOf{abs(crop.cells[it]-ref.cells[it])}/crop.cells.size+(ratio*50).toInt()
            if(score>19)continue
            for(i in indices)scores[i]=minOf(scores[i]?:Int.MAX_VALUE,score)
        }
        return scores.keys.sortedWith(compareBy<Int>{scores[it]}.thenBy{it}).take(3)
    }
}
