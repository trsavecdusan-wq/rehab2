package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject

/** Original small shape-placement activity. Collisions are blocked moves, never clinical errors. */
class FallingBlocks private constructor(val level:Int,val seed:Long,private val board:IntArray,
    var placed:Int,var lines:Int,var shape:Int,var rotation:Int,var x:Int,var y:Int,var finished:Boolean) {
    val columns get()=dimensions(level).first
    val rows get()=dimensions(level).second
    constructor(level:Int,seed:Long):this(level,seed,IntArray(dimensions(level).let{it.first*it.second}),0,0,0,0,0,0,false){spawn()}
    fun cell(col:Int,row:Int)=board[row*columns+col]
    fun cells(turn:Int=rotation):List<Pair<Int,Int>> {
        var points=shapes[shape]
        repeat(turn){points=points.map{(a,b)->-b to a};val minX=points.minOf{it.first};val minY=points.minOf{it.second};points=points.map{it.first-minX to it.second-minY}}
        return points
    }
    private fun fits(a:Int,b:Int,turn:Int=rotation)=cells(turn).all{(dx,dy)->a+dx in 0 until columns&&b+dy in 0 until rows&&cell(a+dx,b+dy)==0}
    fun move(dx:Int):Boolean {require(dx in -1..1);if(finished||!fits(x+dx,y))return false;x+=dx;return true}
    fun rotate():Boolean {val next=(rotation+1)%4;if(finished||!fits(x,y,next))return false;rotation=next;return true}
    fun landing():Int {var down=y;while(!finished&&fits(x,down+1))down++;return down}
    fun down():Boolean {if(finished)return false;if(fits(x,y+1)){y++;return true};lock();return true}
    fun drop():Boolean {if(finished)return false;y=landing();lock();return true}
    private fun lock(){cells().forEach{(dx,dy)->board[(y+dy)*columns+x+dx]=shape+1};placed++
        var target=rows-1
        for(row in rows-1 downTo 0){if((0 until columns).all{cell(it,row)!=0}){lines++;continue}
            for(col in 0 until columns)board[target*columns+col]=cell(col,row);target--}
        while(target>=0){for(col in 0 until columns)board[target*columns+col]=0;target--}
        if(placed>=12){finished=true;return};spawn()
    }
    private fun spawn(){shape=java.util.Random(seed xor (placed.toLong()*7919L)).nextInt(if(level==1)2 else if(level<4)4 else shapes.size)
        rotation=0;x=(columns-cells().maxOf{it.first}-1)/2;y=0;finished=!fits(x,y)}
    fun snapshot()=JSONObject().put("schema",1).put("level",level).put("seed",seed).put("board",JSONArray(board.toList())).put("placed",placed)
        .put("lines",lines).put("shape",shape).put("rotation",rotation).put("x",x).put("y",y).put("finished",finished)
    companion object {
        private val shapes=listOf(listOf(0 to 0),listOf(0 to 0,1 to 0),listOf(0 to 0,1 to 0,0 to 1,1 to 1),
            listOf(0 to 0,0 to 1,1 to 1),listOf(0 to 0,1 to 0,2 to 0,1 to 1),listOf(0 to 0,1 to 0,2 to 0))
        fun dimensions(level:Int):Pair<Int,Int>{require(level in 1..6);return listOf(4 to 6,5 to 8,6 to 10,8 to 12,8 to 16,10 to 20)[level-1]}
        fun restore(v:JSONObject):FallingBlocks {
            require(v.getInt("schema")==1);val level=v.getInt("level");val (cols,rows)=dimensions(level);val a=v.getJSONArray("board")
            require(a.length()==cols*rows);val board=IntArray(a.length()){a.getInt(it).also{n->require(n in 0..shapes.size)}}
            val shape=v.getInt("shape");val rotation=v.getInt("rotation");val placed=v.getInt("placed");val lines=v.getInt("lines")
            require(shape in shapes.indices&&rotation in 0..3&&placed in 0..12&&lines in 0..48)
            val g=FallingBlocks(level,v.getLong("seed"),board,placed,lines,shape,rotation,v.getInt("x"),v.getInt("y"),v.getBoolean("finished"))
            require(g.x in 0 until cols&&g.y in 0 until rows)
            require(if(g.finished)placed==12||!g.fits(g.x,g.y) else placed<12&&g.fits(g.x,g.y))
            return g
        }
    }
}
