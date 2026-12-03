package com.spike.punkpet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class SpikeService:Service() {
    companion object {
        const val ACTION_STOP="com.spike.punkpet.STOP"
        const val ACTION_SETTINGS="com.spike.punkpet.SETTINGS"
        private const val CHANNEL="spike_punk"
    }
    private lateinit var wm:WindowManager
    private lateinit var view:SpikeView
    private lateinit var params:WindowManager.LayoutParams
    private val handler=Handler(Looper.getMainLooper())
    private var running=false
    private var dragging=false
    private var x=70f
    private var y=270f
    private var vx=0f
    private var vy=0f
    private var speed=1f
    private var sizePx=160
    private var lastTouch=SystemClock.uptimeMillis()
    private var lastTick=0L
    private var until=0L
    private var direction=1
    private var state=SpikeView.State.IDLE
    private var boundsW=900
    private var boundsH=1800
    private var registered=false

    private val settingsReceiver=object:BroadcastReceiver() {
        override fun onReceive(context:Context?,intent:Intent?) { if(intent?.action==ACTION_SETTINGS)readSettings() }
    }

    private val tick=object:Runnable {
        override fun run() {
            if(!running)return
            val now=SystemClock.uptimeMillis()
            val dt=if(lastTick==0L) .04f else ((now-lastTick)/1000f).coerceIn(.01f,.075f)
            lastTick=now
            if(!dragging) animate(now,dt)
            view.elapsed+=dt
            view.state=state
            view.facing=direction
            view.invalidate()
            handler.postDelayed(this,40)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,"Spike está activo",NotificationManager.IMPORTANCE_LOW))
        startForeground(29,notification())
        wm=getSystemService(WINDOW_SERVICE) as WindowManager
        if(Build.VERSION.SDK_INT>=33)registerReceiver(settingsReceiver,IntentFilter(ACTION_SETTINGS),RECEIVER_NOT_EXPORTED)
        else registerReceiver(settingsReceiver,IntentFilter(ACTION_SETTINGS))
        registered=true
    }

    private fun notification():Notification {
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,1,Intent(this,SpikeService::class.java).setAction(ACTION_STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_spike)
            .setContentTitle("Spike anda suelto")
            .setContentText("Toca para configurar o pulsa Detener")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null,"Detener",stop).build())
            .setOngoing(true).build()
    }

    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action==ACTION_STOP){stopSelf();return START_NOT_STICKY}
        if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY}
        if(!running)show()
        return START_STICKY
    }

    private fun readSettings() {
        val prefs=getSharedPreferences("spike",MODE_PRIVATE)
        val density=resources.displayMetrics.density
        sizePx=((85+prefs.getInt("size",50)*.85f)*density).roundToInt()
        speed=.45f+prefs.getInt("speed",50)*.018f
        if(::params.isInitialized&&running){
            params.width=sizePx
            params.height=(sizePx*1.14f).roundToInt()
            constrain()
            update()
        }
    }
    private fun constrain() {
        val metrics=resources.displayMetrics
        boundsW=metrics.widthPixels.coerceAtLeast(params.width)
        boundsH=metrics.heightPixels.coerceAtLeast(params.height)
        x=x.coerceIn(0f,(boundsW-params.width).coerceAtLeast(0).toFloat())
        y=y.coerceIn(0f,(boundsH-params.height).coerceAtLeast(0).toFloat())
    }
    private fun update(){
        if(!running)return
        params.x=x.roundToInt();params.y=y.roundToInt()
        try{wm.updateViewLayout(view,params)}catch(_:Exception){}
    }
    private fun set(s:SpikeView.State,duration:Long){state=s;until=SystemClock.uptimeMillis()+duration}
    private fun show(){
        view=SpikeView(this)
        params=WindowManager.LayoutParams(160,184,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {gravity=Gravity.TOP or Gravity.START;setTitle("Spike mascota")}
        readSettings()
        params.width=sizePx
        params.height=(sizePx*1.14f).roundToInt()
        val prefs=getSharedPreferences("spike",MODE_PRIVATE)
        x=prefs.getFloat("x",70f);y=prefs.getFloat("y",270f)
        constrain()
        params.x=x.roundToInt();params.y=y.roundToInt()

        view.setOnTouchListener(object:View.OnTouchListener {
            var startX=0f;var startY=0f;var touchX=0f;var touchY=0f;var moved=false
            override fun onTouch(v:View,e:MotionEvent):Boolean {
                when(e.actionMasked){
                    MotionEvent.ACTION_DOWN->{
                        dragging=true;moved=false
                        startX=x;startY=y;touchX=e.rawX;touchY=e.rawY
                        lastTouch=SystemClock.uptimeMillis()
                        return true
                    }
                    MotionEvent.ACTION_MOVE->{
                        val dx=e.rawX-touchX;val dy=e.rawY-touchY
                        if(abs(dx)>8||abs(dy)>8)moved=true
                        if(moved){x=startX+dx;y=startY+dy;constrain();update()}
                        return true
                    }
                    MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
                        dragging=false;lastTouch=SystemClock.uptimeMillis()
                        if(!moved&&e.actionMasked==MotionEvent.ACTION_UP)set(SpikeView.State.TOUCH,1000)
                        else set(SpikeView.State.IDLE,850)
                        vx=0f;vy=0f
                        getSharedPreferences("spike",MODE_PRIVATE).edit().putFloat("x",x).putFloat("y",y).apply()
                        return true
                    }
                }
                return true
            }
        })
        try {
            wm.addView(view,params)
            running=true
            lastTick=SystemClock.uptimeMillis()
            set(SpikeView.State.WAVE,1200)
            handler.post(tick)
        }catch(_:Exception){stopSelf()}
    }
    private fun choose(now:Long){
        val roll=Random.nextInt(100)
        when {
            now-lastTouch>65000&&roll<55->{vx=0f;vy=0f;set(SpikeView.State.SLEEP,Random.nextLong(6000,16000))}
            roll<22->{vx=0f;set(SpikeView.State.IDLE,Random.nextLong(1200,3500))}
            roll<65->{direction=if(Random.nextBoolean())1 else -1;vx=direction*(38+Random.nextInt(42))*speed;set(SpikeView.State.WALK,Random.nextLong(1600,4300))}
            roll<78->{vx=direction*28f*speed;vy=-210f*speed;set(SpikeView.State.JUMP,1000)}
            roll<88->{vx=0f;set(SpikeView.State.SIT,Random.nextLong(1800,4100))}
            else->{direction=if(Random.nextBoolean())1 else -1;vx=direction*180f*speed;set(SpikeView.State.MISCHIEF,Random.nextLong(350,850))}
        }
    }
    private fun animate(now:Long,dt:Float){
        if(now>until)choose(now)
        if(state==SpikeView.State.JUMP){vy+=550f*dt;y+=vy*dt}
        if(state==SpikeView.State.WALK||state==SpikeView.State.JUMP||state==SpikeView.State.MISCHIEF)x+=vx*dt
        val maxX=(boundsW-params.width).coerceAtLeast(0).toFloat()
        val maxY=(boundsH-params.height).coerceAtLeast(0).toFloat()
        if(x<0f||x>maxX){
            x=x.coerceIn(0f,maxX);direction=-direction;vx=-vx
            if(state==SpikeView.State.MISCHIEF)set(SpikeView.State.SIT,1200)
        }
        if(y<0f){y=0f;vy=0f}
        if(y>maxY){y=maxY;vy=0f;if(state==SpikeView.State.JUMP)set(SpikeView.State.IDLE,700)}
        update()
    }
    override fun onConfigurationChanged(newConfig:android.content.res.Configuration){
        super.onConfigurationChanged(newConfig);if(running){constrain();update()}
    }
    override fun onDestroy(){
        running=false
        handler.removeCallbacksAndMessages(null)
        if(registered)unregisterReceiver(settingsReceiver)
        if(::view.isInitialized)try{wm.removeView(view)}catch(_:Exception){}
        super.onDestroy()
    }
    override fun onBind(intent:Intent?):IBinder?=null
}
