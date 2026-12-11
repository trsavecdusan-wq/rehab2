package com.rehab2.rehabilitation

import android.graphics.*
import android.graphics.drawable.Drawable

/** Original vector drawing; no external or patient image files. */
class GardenPicture(private val stage:Int,size:Int):Drawable() {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    init{setBounds(0,0,size,size)}
    override fun draw(canvas:Canvas){
        canvas.save();canvas.translate(bounds.left.toFloat(),bounds.top.toFloat());canvas.scale(bounds.width()/100f,bounds.height()/100f)
        paint.style=Paint.Style.FILL;paint.color=0xffe6f0e2.toInt();canvas.drawRoundRect(0f,0f,100f,100f,8f,8f,paint)
        paint.color=0xff75503a.toInt();canvas.drawRoundRect(12f,78f,88f,94f,6f,6f,paint)
        if(stage==0){paint.color=0xffdfbb7a.toInt();canvas.drawOval(42f,80f,55f,87f,paint)}
        if(stage>0){
            paint.color=0xff315b35.toInt();paint.strokeWidth=5f;canvas.drawLine(50f,80f,50f,if(stage==1)51f else 37f,paint)
            canvas.drawOval(31f,55f,50f,67f,paint);canvas.drawOval(50f,47f,69f,59f,paint)
        }
        if(stage>=2){
            paint.color=0xffb64e79.toInt()
            repeat(6){canvas.save();canvas.rotate(it*60f,50f,30f);canvas.drawOval(43f,8f,57f,29f,paint);canvas.restore()}
            paint.color=0xffffd477.toInt();canvas.drawCircle(50f,30f,9f,paint)
        }
        if(stage==3){paint.color=0xff426a94.toInt();val wrap=Path();wrap.moveTo(29f,58f);wrap.lineTo(71f,58f);wrap.lineTo(56f,87f);wrap.lineTo(44f,87f);wrap.close();canvas.drawPath(wrap,paint)}
        canvas.restore()
    }
    override fun setAlpha(alpha:Int){paint.alpha=alpha}
    override fun setColorFilter(filter:ColorFilter?){paint.colorFilter=filter}
    @Deprecated("Drawable opacity") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
