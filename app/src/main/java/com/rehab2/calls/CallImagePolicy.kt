package com.rehab2.calls

import java.io.ByteArrayOutputStream
import java.io.File

/** Geometry and publication for the ephemeral call copy only. */
internal object CallImagePolicy {
    const val CAP=240*1024
    fun sample(width:Int,height:Int):Int{
        require(width in 1..65536 && height in 1..65536)
        var step=1
        while(maxOf(width,height)>1024*step)step*=2
        return step
    }
    // Rotate clockwise, then reflect across the vertical axis of the result.
    fun rotation(exif:Int)=when(exif){3->180;5,6->90;7,8->-90;else->0}
    fun reflection(exif:Int)=when(exif){2,5,7->1;4->2;else->0}
    fun size(width:Int,height:Int,edge:Int):IntArray{
        require(width in 1..65536 && height in 1..65536 && edge in 128..512)
        val longest=maxOf(width,height)
        val scale=minOf(longest,edge)
        fun fit(side:Int)=maxOf(1,(side*scale+longest/2)/longest)
        return intArrayOf(fit(width),fit(height))
    }
    fun writeCopy(file:File,data:ByteArrayOutputStream):File{
        require(data.size() in 1..CAP)
        file.parentFile?.mkdirs()
        check(file.createNewFile())
        var complete=false
        try{
            file.outputStream().use{data.writeTo(it)}
            check(file.length()==data.size().toLong())
            complete=true
            return file
        }finally{if(!complete)file.delete()}
    }
}
