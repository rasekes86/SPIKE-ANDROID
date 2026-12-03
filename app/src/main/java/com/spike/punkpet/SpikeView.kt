package com.spike.punkpet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.sin

/** Transparent, resolution-independent chibi punk hedgehog. */
class SpikeView(context: Context):View(context) {
    enum class State { IDLE, WALK, JUMP, SIT, SLEEP, TOUCH, MISCHIEF, WAVE }
    var state=State.IDLE
    var facing=1
    var elapsed=0f
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin=Paint.Join.ROUND;strokeCap=Paint.Cap.ROUND }
    private val dark=Color.rgb(42,30,49)
    private val hot=Color.rgb(243,57,146)
    private val cream=Color.rgb(255,232,210)
    private fun polygon(vararg v:Float):Path {
        val path=Path();path.moveTo(v[0],v[1])
        for(i in 2 until v.size step 2) path.lineTo(v[i],v[i+1])
        path.close();return path
    }
    private fun draw(c:Canvas,color:Int,p:Path){paint.color=color;paint.style=Paint.Style.FILL;c.drawPath(p,paint)}
    private fun oval(c:Canvas,color:Int,l:Float,t:Float,r:Float,b:Float){paint.color=color;paint.style=Paint.Style.FILL;c.drawOval(l,t,r,b,paint)}
    private fun line(c:Canvas,color:Int,x:Float,y:Float,xx:Float,yy:Float,width:Float=3f) {
        paint.color=color;paint.style=Paint.Style.STROKE;paint.strokeWidth=width;c.drawLine(x,y,xx,yy,paint);paint.style=Paint.Style.FILL
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val s=minOf(width/112f,height/130f)
        canvas.save()
        canvas.translate((width-112*s)/2,(height-130*s)/2);canvas.scale(s,s)
        if(state!=State.JUMP)oval(canvas,0x44302040,27f,117f,83f,124f)
        canvas.save()
        val bob=when(state){
            State.WALK->sin(elapsed*15f)*2.8f
            State.MISCHIEF->sin(elapsed*24f)*4f
            State.JUMP->-12f
            else->sin(elapsed*3f)*1.5f
        }
        canvas.translate(56f,66f+bob);canvas.scale(facing.toFloat(),1f);canvas.translate(-56f,-66f)
        if(state==State.SLEEP){canvas.translate(0f,20f);canvas.rotate(72f,56f,82f)}
        if(state==State.SIT)canvas.translate(0f,9f)
        // Dark quills and pink punk stripes
        draw(canvas,dark,polygon(35f,45f,15f,32f,23f,51f,5f,53f,20f,65f,9f,83f,29f,77f,24f,102f,46f,88f,66f,91f,85f,75f,84f,47f))
        draw(canvas,0xFF65395D.toInt(),polygon(34f,45f,17f,35f,27f,54f,15f,56f,30f,67f,18f,79f,45f,74f,38f,91f,60f,81f,76f,67f))
        // Wild pink mohawk
        draw(canvas,dark,polygon(31f,47f,18f,18f,38f,28f,41f,2f,56f,21f,74f,5f,72f,28f,89f,19f,79f,53f,47f,59f))
        draw(canvas,hot,polygon(34f,45f,23f,23f,41f,32f,44f,9f,56f,28f,70f,13f,69f,35f,82f,27f,74f,50f,46f,55f))
        draw(canvas,0xFFFF8FC3.toInt(),polygon(42f,36f,46f,16f,51f,40f,61f,29f,58f,45f))
        // Ears
        oval(canvas,dark,29f,41f,51f,67f);oval(canvas,0xFFFFB0B4.toInt(),33f,46f,47f,62f)
        oval(canvas,dark,72f,41f,94f,67f);oval(canvas,0xFFFFB0B4.toInt(),76f,46f,90f,62f)
        // Biker jacket, scarf and little shoes
        draw(canvas,dark,polygon(38f,88f,75f,88f,87f,113f,29f,113f))
        draw(canvas,0xFFEF394E.toInt(),polygon(43f,87f,68f,87f,56f,104f))
        oval(canvas,dark,29f,108f,52f,120f);oval(canvas,dark,61f,108f,85f,120f)
        oval(canvas,0xFFB05D7D.toInt(),34f,114f,46f,118f);oval(canvas,0xFFB05D7D.toInt(),67f,114f,79f,118f)
        // Face
        val face=Path().apply {
            moveTo(28f,65f);cubicTo(24f,45f,77f,41f,88f,63f)
            cubicTo(101f,79f,80f,99f,56f,99f)
            cubicTo(33f,99f,23f,87f,28f,65f);close()
        }
        draw(canvas,dark,face)
        canvas.save();canvas.scale(.94f,.93f,56f,76f);draw(canvas,cream,face);canvas.restore()
        oval(canvas,0xFFFFB3AA.toInt(),31f,79f,42f,86f);oval(canvas,0xFFFFB3AA.toInt(),78f,79f,89f,86f)
        // Patch on cheek
        paint.color=0xFFDAAA80.toInt();canvas.save();canvas.rotate(-18f,38f,82f);canvas.drawRoundRect(32f,79f,45f,85f,2f,2f,paint);canvas.restore()
        when(state){
            State.SLEEP->{line(canvas,dark,39f,71f,50f,71f);line(canvas,dark,65f,71f,77f,71f)}
            State.TOUCH->{oval(canvas,dark,39f,66f,49f,78f);oval(canvas,dark,67f,66f,77f,78f)}
            State.MISCHIEF->{line(canvas,dark,39f,69f,50f,74f);line(canvas,dark,66f,74f,78f,69f)}
            else->{oval(canvas,dark,39f,68f,50f,76f);oval(canvas,dark,67f,68f,78f,76f)}
        }
        if(state!=State.SLEEP){
            oval(canvas,Color.WHITE,42f,69f,45f,72f);oval(canvas,Color.WHITE,70f,69f,73f,72f)
        }
        oval(canvas,dark,55f,78f,62f,83f)
        if(state==State.SLEEP)line(canvas,dark,56f,85f,62f,85f,2f)
        else draw(canvas,0xFFB73C5B.toInt(),polygon(53f,85f,60f,92f,68f,84f,61f,87f))
        if(state==State.TOUCH||state==State.WAVE) {
            line(canvas,dark,78f,100f,91f,84f,10f);oval(canvas,cream,85f,77f,99f,89f)
        } else {
            line(canvas,dark,78f,100f,88f,106f,10f);oval(canvas,cream,83f,100f,94f,112f)
        }
        line(canvas,dark,36f,100f,25f,107f,10f);oval(canvas,cream,20f,101f,33f,114f)
        oval(canvas,0xFFDDDBE0.toInt(),35f,103f,39f,107f);oval(canvas,0xFFDDDBE0.toInt(),73f,103f,77f,107f)
        canvas.restore()
        paint.color=hot;paint.textSize=16f;paint.isFakeBoldText=true
        if(state==State.SLEEP)canvas.drawText("z z Z",70f,25f,paint)
        if(state==State.TOUCH)canvas.drawText("!",90f,27f,paint)
        canvas.restore()
    }
}
