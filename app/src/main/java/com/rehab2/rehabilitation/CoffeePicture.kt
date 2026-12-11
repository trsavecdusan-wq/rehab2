package com.rehab2.rehabilitation

import android.graphics.*
import android.graphics.drawable.Drawable

/** Original small illustrations for the three planning choices; labels are rendered by the app. */
class CoffeePicture(private val category:Int,private val option:Int,size:Int):Drawable() {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var opacity=255
    init{require(category in 0..2&&option in 0..3);setBounds(0,0,size,size)}
    override fun draw(canvas:Canvas){
        val saved=canvas.save();canvas.translate(bounds.left.toFloat(),bounds.top.toFloat());canvas.scale(bounds.width()/100f,bounds.height()/100f)
        fun color(value:Long){paint.color=value.toInt();paint.alpha=opacity;paint.style=Paint.Style.FILL;paint.strokeWidth=4f}
        fun line(x:Float,y:Float,x2:Float,y2:Float){canvas.drawLine(x,y,x2,y2,paint)}
        fun person(x:Float,y:Float,tone:Long){color(tone);canvas.drawCircle(x,y,9f,paint);canvas.drawRoundRect(x-11,y+12,x+11,y+38,5f,5f,paint)}
        when(category){
            0->{
                color(0xff687c65);canvas.drawRoundRect(7f,75f,93f,84f,4f,4f,paint)
                if(option==2){color(0xff4b794a);canvas.drawCircle(30f,37f,23f,paint);color(0xff79543b);canvas.drawRect(26f,40f,34f,77f,paint)}
                if(option==0){color(0xffb86245);val p=Path();p.moveTo(12f,34f);p.lineTo(50f,12f);p.lineTo(88f,34f);p.close();canvas.drawPath(p,paint);color(0xff5b514a);line(50f,32f,50f,68f)}
                if(option==1||option==3){color(0xffc7aa83);canvas.drawRoundRect(13f,24f,87f,75f,3f,3f,paint);color(0xff557991);canvas.drawRect(22f,34f,43f,54f,paint)
                    if(option==3){color(0xff8b5348);val p=Path();p.moveTo(7f,25f);p.lineTo(50f,5f);p.lineTo(93f,25f);p.close();canvas.drawPath(p,paint)}
                }
                color(0xff4e5154);canvas.drawRoundRect(47f,55f,87f,61f,3f,3f,paint);line(54f,60f,54f,76f);line(80f,60f,80f,76f)
            }
            1->{when(option){
                0->{person(31f,31f,0xff3d6c86);person(69f,31f,0xffa26342)}
                1->{person(25f,29f,0xff3d6c86);person(75f,29f,0xffa26342);person(50f,47f,0xff527b5a)}
                2->person(50f,30f,0xff3d6c86)
                else->{person(30f,31f,0xff3d6c86);person(70f,31f,0xff527b5a);color(0xffffffff);canvas.drawRect(63f,53f,77f,57f,paint);canvas.drawRect(68f,48f,72f,62f,paint)}
            }}
            else->{
                color(if(option<2)0xff62778a else 0xff547f95)
                if(option<2){paint.style=Paint.Style.STROKE;canvas.drawOval(66f,34f,89f,59f,paint);paint.style=Paint.Style.FILL;canvas.drawRoundRect(20f,28f,73f,75f,11f,11f,paint)
                    color(if(option==0)0xff73523a else 0xffaf7b3b);canvas.drawOval(24f,25f,69f,38f,paint)
                    if(option==1){color(0xfff1ead6);line(61f,32f,62f,52f);canvas.drawRect(57f,50f,68f,62f,paint)}
                    color(0xff62778a);canvas.drawOval(13f,76f,81f,83f,paint)
                }else{paint.style=Paint.Style.STROKE;canvas.drawRoundRect(24f,17f,76f,84f,6f,6f,paint);paint.style=Paint.Style.FILL
                    color(if(option==2)0xff8bc4db else 0xffe6aa45);canvas.drawRect(29f,42f,71f,79f,paint)
                    if(option==3){color(0xffe4ae53);canvas.drawCircle(73f,27f,14f,paint);color(0xfff2d89d);canvas.drawCircle(73f,27f,9f,paint)}
                }
            }
        };canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha:Int){opacity=alpha.coerceIn(0,255);invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){paint.colorFilter=filter;invalidateSelf()}
    @Deprecated("Drawable opacity") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
