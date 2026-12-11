package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

/** Bounded vector document. Coordinates use a square 0..10000 space, never screen pixels. */
class DrawingDocument(val motif:String,val mode:String,val character:String="") {
    data class Point(val x:Int,val y:Int) { init{require(x in 0..10000&&y in 0..10000)} }
    data class Stroke(val tool:String,val color:String,val width:Int,val points:List<Point>) {
        init{require(tool in tools&&color in colors&&width in 2..24&&points.size in 1..MAX_STROKE_POINTS)}
    }
    private val ink=mutableListOf<Stroke>()
    private val undone=mutableListOf<Stroke>()
    var undoCount=0;private set
    var redoCount=0;private set
    init{require(motif in motifs&&mode in modes);require(if(motif=="letter")character in characters else character.isEmpty())}
    val strokes get()=ink.toList()
    val points get()=ink.sumOf{it.points.size}
    val canUndo get()=ink.isNotEmpty()
    val canRedo get()=undone.isNotEmpty()
    fun add(stroke:Stroke):Boolean {
        if(ink.size>=MAX_STROKES||points+stroke.points.size>MAX_POINTS)return false
        // Own a defensive copy; caller buffers cannot mutate an already persisted document.
        ink.add(stroke.copy(points=stroke.points.toList()));undone.clear();return true
    }
    fun undo():Boolean {if(!canUndo||undoCount>=100000)return false;undone.add(ink.removeAt(ink.lastIndex));undoCount++;return true}
    fun redo():Boolean {if(!canRedo||redoCount>=100000)return false;ink.add(undone.removeAt(undone.lastIndex));redoCount++;return true}
    private fun encoded(rows:List<Stroke>)=JSONArray(rows.map{s->JSONObject().put("tool",s.tool).put("color",s.color).put("width",s.width)
        .put("points",JSONArray(s.points.map{JSONArray(listOf(it.x,it.y))}))})
    fun snapshot()=JSONObject().put("schema",1).put("motif",motif).put("mode",mode).put("character",character)
        .put("strokes",encoded(ink)).put("undone",encoded(undone)).put("undoCount",undoCount).put("redoCount",redoCount)
    companion object {
        const val MAX_STROKES=200
        const val MAX_STROKE_POINTS=512
        const val MAX_POINTS=16000
        val motifs=listOf("free","line","circle","square","triangle","flower","tree","butterfly","dots","letter")
        val modes=listOf("free","trace","copy")
        val tools=listOf("pen","line","ellipse","rectangle","triangle")
        val colors=listOf("blue","black","green","red")
        val characters=("ABCDEFGHIJKLMNOPQRSTUVWXYZČŠŽАБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЬЮЯ0123456789").map{it.toString()}.distinct()
        fun restore(v:JSONObject):DrawingDocument {
            require(v.getInt("schema")==1)
            val doc=DrawingDocument(v.getString("motif"),v.getString("mode"),v.getString("character"))
            fun decode(key:String):List<Stroke>{val rows=v.getJSONArray(key);require(rows.length()<=MAX_STROKES)
                return (0 until rows.length()).map{i->val s=rows.getJSONObject(i);val ps=s.getJSONArray("points");require(ps.length() in 1..MAX_STROKE_POINTS)
                    Stroke(s.getString("tool"),s.getString("color"),s.getInt("width"),(0 until ps.length()).map{j->val p=ps.getJSONArray(j);require(p.length()==2);Point(p.getInt(0),p.getInt(1))})}}
            val ink=decode("strokes");val undone=decode("undone")
            require(ink.size+undone.size<=MAX_STROKES&&(ink+undone).sumOf{it.points.size}<=MAX_POINTS)
            doc.ink.addAll(ink);doc.undone.addAll(undone)
            doc.undoCount=v.getInt("undoCount");doc.redoCount=v.getInt("redoCount");require(doc.undoCount in 0..100000&&doc.redoCount in 0..100000)
            return doc
        }
        /** Original geometric guides; not clinical scores or third-party art. */
        fun guide(motif:String):List<List<Point>> {
            require(motif in motifs)
            fun line(vararg xy:Int)=xy.toList().chunked(2).map{Point(it[0],it[1])}
            fun oval(cx:Int,cy:Int,rx:Int,ry:Int)= (0..60).map{i->val a=2*PI*i/60;Point((cx+rx*cos(a)).roundToInt(),(cy+ry*sin(a)).roundToInt())}
            return when(motif){
                "line"->listOf(line(1800,5000,8200,5000))
                "circle"->listOf(oval(5000,5000,3000,3000))
                "square"->listOf(line(2000,2000,8000,2000,8000,8000,2000,8000,2000,2000))
                "triangle"->listOf(line(5000,1800,8200,8000,1800,8000,5000,1800))
                "flower"->listOf(line(5000,4500,5000,8500),oval(5000,3500,1000,1000),oval(5000,1700,800,1100),oval(5000,5300,800,1100),oval(3200,3500,1100,800),oval(6800,3500,1100,800),line(5000,7200,7200,6200,6500,7700,5000,7200))
                "tree"->listOf(line(5000,1200,2200,4200,3500,4200,1500,7000,4500,7000,4500,8700,5500,8700,5500,7000,8500,7000,6500,4200,7800,4200,5000,1200))
                "butterfly"->listOf(oval(5000,5200,400,2400),oval(2900,3700,1700,1800),oval(7100,3700,1700,1800),oval(3400,6800,1200,1400),oval(6600,6800,1200,1400),line(4800,3000,4000,1600),line(5200,3000,6000,1600))
                "dots"->listOf(line(1800,7200,3400,4000,5000,6200,6600,2800,8200,5000))
                else->emptyList()
            }
        }
        fun path(stroke:Stroke):List<Point> {
            if(stroke.tool=="pen"||stroke.points.size==1)return stroke.points
            val a=stroke.points.first();val b=stroke.points.last()
            return when(stroke.tool){
                "line"->listOf(a,b)
                "rectangle"->listOf(a,Point(b.x,a.y),b,Point(a.x,b.y),a)
                "triangle"->listOf(Point((a.x+b.x)/2,a.y),b,Point(a.x,b.y),Point((a.x+b.x)/2,a.y))
                else->(0..60).map{i->val angle=2*PI*i/60;Point(((a.x+b.x)/2.0+abs(b.x-a.x)/2.0*cos(angle)).roundToInt(),((a.y+b.y)/2.0+abs(b.y-a.y)/2.0*sin(angle)).roundToInt())}
            }
        }
    }
}
