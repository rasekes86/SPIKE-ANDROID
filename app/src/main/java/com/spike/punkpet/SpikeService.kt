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
import android.os.BatteryManager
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

/**
 * Vida Propia v3: small local physics/behavior engine.
 * Never reads other applications' contents; only its own overlay and Android battery state.
 */
class SpikeService : Service() {
    companion object {
        const val ACTION_STOP = "com.spike.punkpet.STOP"
        const val ACTION_SETTINGS = "com.spike.punkpet.SETTINGS"
        private const val CHANNEL = "spike_punk"
    }
    private enum class Mood { HAPPY, CURIOUS, MISCHIEVOUS, ANNOYED, TIRED, CHARGED }
    private enum class Motion { GROUND, AIR, CLIMB, HIDE }
    private lateinit var wm: WindowManager
    private lateinit var view: SpikeView
    private lateinit var params: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var dragging = false
    private var x = 70f
    private var y = 270f
    private var vx = 0f
    private var vy = 0f
    private var speed = 1f
    private var sizePx = 160
    private var boundsW = 900
    private var boundsH = 1800
    private var direction = 1
    private var state = SpikeView.State.IDLE
    private var mood = Mood.CURIOUS
    private var motion = Motion.GROUND
    private var lastTouch = SystemClock.uptimeMillis()
    private var lastTick = 0L
    private var until = 0L
    private var tapCount = 0
    private var lastTap = 0L
    private var hideAtRight = false
    private var charge = false
    private var batteryPct = 100
    private var registeredSettings = false
    private var registeredBattery = false
    private val random = Random.Default
    private val gravity get() = 930f * resources.displayMetrics.density
    private val jumpImpulse get() = -400f * resources.displayMetrics.density

    private val settingsReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i?.action == ACTION_SETTINGS) readSettings()
        }
    }
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) batteryPct = level * 100 / scale
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val newCharge = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (newCharge != charge && running && !dragging) {
                charge = newCharge
                if (charge) {
                    mood = Mood.CHARGED
                    set(SpikeView.State.CHARGED, 2100)
                } else {
                    mood = Mood.CURIOUS
                    set(SpikeView.State.IDLE, 1300)
                }
            } else charge = newCharge
        }
    }
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastTick) / 1000f).coerceIn(.005f, .05f)
            lastTick = now
            if (!dragging) step(now, dt)
            view.elapsed += dt
            view.state = state
            view.facing = direction
            view.invalidate()
            handler.postDelayed(this, 40L)
        }
    }
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Spike está activo", NotificationManager.IMPORTANCE_LOW))
        startForeground(29, notification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(settingsReceiver, IntentFilter(ACTION_SETTINGS), RECEIVER_NOT_EXPORTED)
        else registerReceiver(settingsReceiver, IntentFilter(ACTION_SETTINGS))
        registeredSettings = true
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        registeredBattery = true
    }
    private fun notification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 1, Intent(this, SpikeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_spike)
            .setContentTitle("Spike · Vida Propia")
            .setContentText("Travieso y explorando tu pantalla")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Detener", stop).build())
            .setOngoing(true).build()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        if (!running) show()
        return START_STICKY
    }
    private fun readSettings() {
        val prefs = getSharedPreferences("spike", MODE_PRIVATE)
        val density = resources.displayMetrics.density
        sizePx = ((85 + prefs.getInt("size", 50) * .85f) * density).roundToInt()
        speed = .45f + prefs.getInt("speed", 50) * .018f
        if (::params.isInitialized && running) {
            params.width = sizePx
            params.height = (sizePx * 1.14f).roundToInt()
            constrain()
            update()
        }
    }
    private fun constrain() {
        val metrics = resources.displayMetrics
        boundsW = metrics.widthPixels.coerceAtLeast(params.width)
        boundsH = metrics.heightPixels.coerceAtLeast(params.height)
        x = x.coerceIn(0f, maxX())
        y = y.coerceIn(0f, maxY())
    }
    private fun maxX() = (boundsW - params.width).coerceAtLeast(0).toFloat()
    private fun maxY() = (boundsH - params.height).coerceAtLeast(0).toFloat()
    private fun update() {
        if (!running) return
        params.x = x.roundToInt()
        params.y = y.roundToInt()
        try { wm.updateViewLayout(view, params) } catch (_: Exception) { }
    }
    private fun set(newState: SpikeView.State, durationMs: Long) {
        state = newState
        until = SystemClock.uptimeMillis() + durationMs
    }
    private fun grounded(): Boolean = y >= maxY() - 2f
    private fun show() {
        view = SpikeView(this)
        params = WindowManager.LayoutParams(160, 184, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            setTitle("Spike mascota")
        }
        readSettings()
        params.width = sizePx
        params.height = (sizePx * 1.14f).roundToInt()
        val prefs = getSharedPreferences("spike", MODE_PRIVATE)
        x = prefs.getFloat("x", 70f)
        y = prefs.getFloat("y", 270f)
        constrain()
        params.x = x.roundToInt()
        params.y = y.roundToInt()
        // Finger gestures only affect Spike's own small window. All other areas remain touch-through.
        view.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f
            var startY = 0f
            var touchX = 0f
            var touchY = 0f
            var downAt = 0L
            var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        dragging = true
                        moved = false
                        startX = x; startY = y
                        touchX = e.rawX; touchY = e.rawY
                        downAt = SystemClock.uptimeMillis()
                        lastTouch = downAt
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - touchX; val dy = e.rawY - touchY
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        if (moved) {
                            x = (startX + dx).coerceIn(0f, maxX())
                            y = (startY + dy).coerceIn(0f, maxY())
                            update()
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        dragging = false
                        val now = SystemClock.uptimeMillis()
                        lastTouch = now
                        vx = 0f; vy = 0f
                        motion = Motion.GROUND
                        if (moved) {
                            mood = Mood.CURIOUS
                            set(SpikeView.State.WAVE, 850)
                        } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                            tapCount = if (now - lastTap < 1600) tapCount + 1 else 1
                            lastTap = now
                            if (now - downAt >= 600) {
                                mood = Mood.HAPPY
                                tapCount = 0
                                set(SpikeView.State.WAVE, 1800)
                            } else if (tapCount >= 3) {
                                mood = Mood.ANNOYED
                                tapCount = 0
                                direction = -direction
                                set(SpikeView.State.ANGRY, 1500)
                            } else {
                                mood = Mood.CURIOUS
                                set(SpikeView.State.TOUCH, 900)
                            }
                        }
                        prefs.edit().putFloat("x", x).putFloat("y", y).apply()
                        return true
                    }
                }
                return true
            }
        })
        try {
            wm.addView(view, params)
            running = true
            lastTick = SystemClock.uptimeMillis()
            set(SpikeView.State.WAVE, 1250)
            handler.post(tick)
        } catch (_: Exception) { stopSelf() }
    }

    private fun choose(now: Long) {
        val roll = random.nextInt(100)
        val inactive = now - lastTouch > 55000
        if (batteryPct <= 15 && !charge && roll < 75) {
            mood = Mood.TIRED; vx = 0f
            set(SpikeView.State.TIRED, random.nextLong(3500, 6000))
            return
        }
        if (inactive && roll < 30) {
            mood = Mood.TIRED; vx = 0f
            set(SpikeView.State.SLEEP, random.nextLong(4500, 11000))
            return
        }
        if (charge && roll < 22) {
            mood = Mood.CHARGED
            set(SpikeView.State.CHARGED, 1600)
            return
        }
        when {
            roll < 18 -> {
                mood = Mood.CURIOUS; vx = 0f
                set(SpikeView.State.IDLE, random.nextLong(900, 2600))
            }
            roll < 46 -> {
                mood = Mood.CURIOUS
                direction = if (random.nextBoolean()) 1 else -1
                vx = direction * (50 + random.nextInt(50)) * speed * resources.displayMetrics.density
                set(SpikeView.State.WALK, random.nextLong(1400, 3500))
            }
            roll < 65 -> {
                mood = Mood.MISCHIEVOUS
                motion = Motion.AIR
                direction = if (random.nextBoolean()) 1 else -1
                vx = direction * 60f * speed * resources.displayMetrics.density
                vy = jumpImpulse * (.65f + random.nextFloat() * .5f)
                set(SpikeView.State.JUMP, 1100)
            }
            roll < 76 -> {
                mood = Mood.HAPPY; vx = 0f
                set(SpikeView.State.SIT, random.nextLong(1800, 4300))
            }
            roll < 89 -> {
                mood = Mood.MISCHIEVOUS
                direction = if (random.nextBoolean()) 1 else -1
                vx = direction * 170f * speed * resources.displayMetrics.density
                set(SpikeView.State.MISCHIEF, random.nextLong(420, 1050))
            }
            roll < 95 -> {
                mood = Mood.MISCHIEVOUS
                // Run to a side and peek back from it.
                hideAtRight = random.nextBoolean()
                motion = Motion.HIDE
                set(SpikeView.State.HIDE, random.nextLong(2400, 4100))
            }
            else -> {
                mood = Mood.MISCHIEVOUS
                motion = Motion.CLIMB
                x = if (random.nextBoolean()) 0f else maxX()
                direction = if (x == 0f) 1 else -1
                vy = -120f * speed * resources.displayMetrics.density
                set(SpikeView.State.CLIMB, random.nextLong(1200, 3500))
            }
        }
    }

    private fun step(now: Long, dt: Float) {
        if (now > until) {
            if (motion == Motion.CLIMB || motion == Motion.HIDE) {
                motion = Motion.AIR
                x = x.coerceIn(0f, maxX())
                vy = jumpImpulse * .38f
                vx = direction * 45f * resources.displayMetrics.density
                set(SpikeView.State.JUMP, 950)
            } else choose(now)
        }
        when (motion) {
            Motion.CLIMB -> {
                x = if (direction > 0) 0f else maxX()
                y -= 125f * speed * resources.displayMetrics.density * dt
                if (y <= 5f) { y = 5f; motion = Motion.AIR; vy = 30f; set(SpikeView.State.JUMP, 850) }
            }
            Motion.HIDE -> {
                // Slide partially off-screen while leaving a visible, draggable corner.
                val target = if (hideAtRight) boundsW - params.width * .32f else -params.width * .68f
                val dx = target - x
                val distance = (240f * speed * resources.displayMetrics.density * dt).coerceAtMost(abs(dx))
                x += if (dx >= 0) distance else -distance
                direction = if (hideAtRight) -1 else 1
                if (abs(dx) < 3f) state = SpikeView.State.HIDE
            }
            Motion.AIR -> {
                x += vx * dt
                vy += gravity * dt
                y += vy * dt
                if (y >= maxY()) {
                    y = maxY(); vy = 0f; motion = Motion.GROUND
                    vx = 0f; set(SpikeView.State.LAND, 500)
                }
            }
            Motion.GROUND -> {
                // Land on a virtual screen floor; don't drift indefinitely or fall beyond it.
                if (state == SpikeView.State.WALK || state == SpikeView.State.MISCHIEF) x += vx * dt
                if (y < maxY()) {
                    vy += gravity * dt
                    y = (y + vy * dt).coerceAtMost(maxY())
                    if (grounded()) vy = 0f
                }
            }
        }
        if (motion != Motion.HIDE && (x <= 0f || x >= maxX())) {
            x = x.coerceIn(0f, maxX())
            if (motion == Motion.GROUND && state == SpikeView.State.WALK) {
                direction = -direction
                vx = -vx
            } else if (motion == Motion.AIR) vx = -vx * .6f
        }
        if (y < 0f) { y = 0f; vy = abs(vy) }
        update()
    }
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (running) { constrain(); motion = Motion.GROUND; update() }
    }
    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        if (registeredSettings) unregisterReceiver(settingsReceiver)
        if (registeredBattery) unregisterReceiver(batteryReceiver)
        if (::view.isInitialized) try { wm.removeView(view) } catch (_: Exception) { }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
