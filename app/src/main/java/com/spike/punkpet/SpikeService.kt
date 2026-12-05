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

/** Spike 3.2 — natural screen-edge movement, explicit landing and visible animation demos. */
class SpikeService : Service() {
    companion object {
        const val ACTION_STOP = "com.spike.punkpet.STOP"
        const val ACTION_SETTINGS = "com.spike.punkpet.SETTINGS"
        const val ACTION_DEMO = "com.spike.punkpet.DEMO"
        const val EXTRA_DEMO = "behavior"
        private const val CHANNEL = "spike_punk"
    }

    private enum class Motion { REST, WALK, DASH, AIR, LAND, APPROACH_CLIMB, CLIMB, APPROACH_HIDE, HIDDEN, EMERGE }
    private lateinit var wm: WindowManager
    private lateinit var view: SpikeView
    private lateinit var params: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())
    private val random = Random.Default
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
    private var wallRight = true
    private var motion = Motion.REST
    private var state = SpikeView.State.IDLE
    private var until = 0L
    private var lastTouch = SystemClock.uptimeMillis()
    private var lastTick = 0L
    private var tapCount = 0
    private var lastTap = 0L
    private var charging = false
    private var batteryPct = 100
    private var settingsRegistered = false
    private var batteryRegistered = false
    private var savedPrefs: android.content.SharedPreferences? = null

    private val density get() = resources.displayMetrics.density
    private val gravityAccel get() = 950f * density
    private val leapVelocity get() = -430f * density
    private fun maxX() = (boundsW - params.width).coerceAtLeast(0).toFloat()
    private fun maxY() = (boundsH - params.height).coerceAtLeast(0).toFloat()
    private fun ground() = y >= maxY() - 2f
    private fun now() = SystemClock.uptimeMillis()
    private fun set(s: SpikeView.State, duration: Long) { state = s; until = now() + duration }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_SETTINGS -> readSettings()
                ACTION_DEMO -> if (running) demo(intent.getStringExtra(EXTRA_DEMO) ?: "")
            }
        }
    }
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) batteryPct = level * 100 / scale
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (plugged != charging && running && !dragging && motion == Motion.REST) {
                set(if (plugged) SpikeView.State.CHARGED else SpikeView.State.IDLE, 2000L)
            }
            charging = plugged
        }
    }
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            val n = now()
            val dt = ((n - lastTick) / 1000f).coerceIn(.005f, .05f)
            lastTick = n
            if (!dragging) step(n, dt)
            view.elapsed += dt
            view.state = state
            view.facing = direction
            view.invalidate()
            handler.postDelayed(this, 40)
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Spike está activo", NotificationManager.IMPORTANCE_LOW))
        startForeground(29, notification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val filters = IntentFilter().apply { addAction(ACTION_SETTINGS); addAction(ACTION_DEMO) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filters, RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, filters)
        settingsRegistered = true
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        batteryRegistered = true
    }
    private fun notification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 1, Intent(this, SpikeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_spike).setContentTitle("Spike · Vida Propia")
            .setContentText("Trepa en bordes reales y salta con física")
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
    private fun measureBounds() {
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            boundsW = b.width().coerceAtLeast(params.width)
            boundsH = b.height().coerceAtLeast(params.height)
        } else {
            val dm = resources.displayMetrics
            boundsW = dm.widthPixels.coerceAtLeast(params.width)
            boundsH = dm.heightPixels.coerceAtLeast(params.height)
        }
    }
    private fun clampPosition() {
        x = x.coerceIn(0f, maxX())
        y = y.coerceIn(0f, maxY())
    }
    private fun readSettings() {
        val pref = getSharedPreferences("spike", MODE_PRIVATE)
        sizePx = ((85 + pref.getInt("size", 50) * .85f) * density).roundToInt()
        speed = .45f + pref.getInt("speed", 50) * .018f
        if (::params.isInitialized && running) {
            params.width = sizePx; params.height = (sizePx * 1.14f).roundToInt()
            measureBounds()
            clampPosition()
            update()
        }
    }
    private fun update() {
        if (!running) return
        params.x = x.roundToInt(); params.y = y.roundToInt()
        try { wm.updateViewLayout(view, params) } catch (_: Exception) { }
    }
    private fun persist() { savedPrefs?.edit()?.putFloat("x", x.coerceIn(0f, maxX()))?.putFloat("y", y.coerceIn(0f, maxY()))?.apply() }
    private fun show() {
        view = SpikeView(this)
        params = WindowManager.LayoutParams(160, 184, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; setTitle("Spike mascota") }
        readSettings()
        params.width = sizePx; params.height = (sizePx * 1.14f).roundToInt()
        measureBounds()
        savedPrefs = getSharedPreferences("spike", MODE_PRIVATE)
        val pref = savedPrefs!!
        x = pref.getFloat("x", 70f)
        y = pref.getFloat("y", 270f)
        clampPosition()
        params.x = x.roundToInt(); params.y = y.roundToInt()
        view.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f; var startY = 0f
            var touchX = 0f; var touchY = 0f
            var startTime = 0L
            var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        dragging = true
                        startTime = now()
                        lastTouch = startTime
                        moved = false
                        startX = x; startY = y
                        touchX = e.rawX; touchY = e.rawY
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
                        lastTouch = now()
                        vx = 0f; vy = 0f
                        if (moved) {
                            // Gravity resumes from the precise release point. No snap to floor.
                            motion = Motion.AIR
                            set(SpikeView.State.FALL, 800)
                        } else {
                            motion = Motion.REST
                            if (e.actionMasked == MotionEvent.ACTION_UP) {
                                tapCount = if (now() - lastTap < 1500) tapCount + 1 else 1
                                lastTap = now()
                                if (now() - startTime >= 600) {
                                    tapCount = 0
                                    set(SpikeView.State.WAVE, 1600)
                                } else if (tapCount >= 3) {
                                    tapCount = 0
                                    direction = -direction
                                    set(SpikeView.State.ANGRY, 1700)
                                } else set(SpikeView.State.TOUCH, 1100)
                            }
                        }
                        persist()
                        return true
                    }
                }
                return true
            }
        })
        try {
            wm.addView(view, params)
            running = true
            lastTick = now()
            motion = Motion.AIR
            set(SpikeView.State.WAVE, 1200)
            handler.post(tick)
        } catch (_: Exception) { stopSelf() }
    }
    private fun startWalk(dash: Boolean = false) {
        direction = if (random.nextBoolean()) 1 else -1
        vx = direction * (if (dash) 170f else 75f) * density * speed
        motion = if (dash) Motion.DASH else Motion.WALK
        set(if (dash) SpikeView.State.MISCHIEF else SpikeView.State.WALK, random.nextLong(1200L, 3000L))
    }
    private fun launchJump(directionOverride: Int? = null, impulse: Float = 1f) {
        direction = directionOverride ?: if (random.nextBoolean()) 1 else -1
        vx = direction * 68f * density * speed
        vy = leapVelocity * impulse
        motion = Motion.AIR
        set(SpikeView.State.JUMP, 2000)
    }
    private fun approachWall(climb: Boolean) {
        // Never teleport: walk all the way to the wall before climbing or hiding.
        wallRight = if (x < maxX() * .28f) false else if (x > maxX() * .72f) true else random.nextBoolean()
        direction = if (wallRight) 1 else -1
        vx = direction * 115f * density * speed
        motion = if (climb) Motion.APPROACH_CLIMB else Motion.APPROACH_HIDE
        set(SpikeView.State.WALK, 10000)
    }
    private fun choose(n: Long) {
        if (batteryPct <= 15 && !charging && random.nextInt(100) < 70) {
            motion = Motion.REST; set(SpikeView.State.TIRED, random.nextLong(2500, 6500)); return
        }
        if (n - lastTouch > 60000 && random.nextInt(100) < 35) {
            motion = Motion.REST; set(SpikeView.State.SLEEP, random.nextLong(4500, 9000)); return
        }
        val r = random.nextInt(100)
        when {
            charging && r < 15 -> { motion = Motion.REST; set(SpikeView.State.CHARGED, 2100) }
            r < 16 -> { motion = Motion.REST; set(SpikeView.State.IDLE, 1300) }
            r < 37 -> startWalk()
            r < 60 -> launchJump()
            r < 72 -> approachWall(true)
            r < 83 -> approachWall(false)
            r < 93 -> startWalk(dash = true)
            else -> { motion = Motion.REST; set(SpikeView.State.SIT, 2100) }
        }
    }
    private fun demo(which: String) {
        if (dragging) return
        when (which) {
            "jump" -> { if (!ground()) { y = maxY(); vy = 0f }; launchJump() }
            "climb" -> { if (!ground()) { y = maxY(); vy = 0f }; approachWall(true) }
            "hide" -> { if (!ground()) { y = maxY(); vy = 0f }; approachWall(false) }
            "angry" -> { motion = Motion.REST; set(SpikeView.State.ANGRY, 2200) }
            "charge" -> { motion = Motion.REST; set(SpikeView.State.CHARGED, 2400) }
            "land" -> { motion = Motion.AIR; y = (maxY() - 140 * density).coerceAtLeast(0f); vx = 0f; vy = 60f * density; set(SpikeView.State.FALL, 1200) }
        }
    }
    private fun step(n: Long, dt: Float) {
        when (motion) {
            Motion.AIR -> {
                x += vx * dt
                vy += gravityAccel * dt
                y += vy * dt
                // Visible ascent and descent have different sprite sequences.
                state = if (vy < 0f) SpikeView.State.JUMP else SpikeView.State.FALL
                if (x <= 0f || x >= maxX()) {
                    x = x.coerceIn(0f, maxX())
                    vx = -vx * .48f
                    direction = if (vx >= 0f) 1 else -1
                }
                if (y < 0f) { y = 0f; vy = abs(vy) * .3f }
                if (y >= maxY()) {
                    y = maxY(); vy = 0f; vx = 0f
                    motion = Motion.LAND
                    set(SpikeView.State.LAND, 520)
                }
            }
            Motion.LAND -> if (n >= until) { motion = Motion.REST; set(SpikeView.State.IDLE, 550) }
            Motion.WALK, Motion.DASH -> {
                x += vx * dt
                if (x <= 0f || x >= maxX()) {
                    x = x.coerceIn(0f, maxX())
                    vx = -vx; direction = -direction
                }
                if (n >= until) { motion = Motion.REST; set(SpikeView.State.IDLE, 450) }
            }
            Motion.APPROACH_CLIMB, Motion.APPROACH_HIDE -> {
                val target = if (wallRight) maxX() else 0f
                val stepX = 130f * density * speed * dt
                x += (target - x).coerceIn(-stepX, stepX)
                state = SpikeView.State.WALK
                if (abs(x - target) < 1.5f) {
                    x = target
                    direction = if (wallRight) 1 else -1
                    if (motion == Motion.APPROACH_CLIMB) {
                        motion = Motion.CLIMB
                        set(SpikeView.State.CLIMB, 2100)
                    } else {
                        motion = Motion.HIDDEN
                        set(SpikeView.State.HIDE, 2800)
                    }
                }
            }
            Motion.CLIMB -> {
                // Must remain flush against the actual left/right screen edge.
                x = if (wallRight) maxX() else 0f
                direction = if (wallRight) 1 else -1
                y = (y - 115f * density * speed * dt).coerceAtLeast(0f)
                if (n >= until || y < 5f) {
                    launchJump(if (wallRight) -1 else 1, .6f)
                }
            }
            Motion.HIDDEN -> {
                // The device screen itself clips Spike; no fake vertical wall in art.
                val target = if (wallRight) boundsW - params.width * .35f else -params.width * .65f
                x += (target - x).coerceIn(-140f * density * dt, 140f * density * dt)
                state = SpikeView.State.HIDE
                if (n >= until) { motion = Motion.EMERGE; set(SpikeView.State.HIDE, 1100) }
            }
            Motion.EMERGE -> {
                val target = if (wallRight) maxX() else 0f
                x += (target - x).coerceIn(-180f * density * dt, 180f * density * dt)
                if (abs(x - target) < 1.5f) {
                    x = target; motion = Motion.REST; set(SpikeView.State.WAVE, 1300)
                }
            }
            Motion.REST -> {
                if (!ground()) {
                    motion = Motion.AIR; vy = 0f; vx = 0f
                } else if (n >= until) choose(n)
            }
        }
        update()
    }
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (running) {
            measureBounds(); clampPosition()
            motion = Motion.AIR; vy = 0f; vx = 0f
            update()
        }
    }
    override fun onDestroy() {
        persist()
        running = false
        handler.removeCallbacksAndMessages(null)
        if (settingsRegistered) unregisterReceiver(receiver)
        if (batteryRegistered) unregisterReceiver(batteryReceiver)
        if (::view.isInitialized) try { wm.removeView(view) } catch (_: Exception) { }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}