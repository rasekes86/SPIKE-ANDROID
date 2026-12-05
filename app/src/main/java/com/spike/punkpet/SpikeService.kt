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
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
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
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Spike 4: a deterministic screen-surface character.
 * No accessibility APIs, no screen capture, no observation of other apps.
 */
class SpikeService : Service() {
    companion object {
        const val ACTION_STOP = "com.spike.punkpet.STOP"
        const val ACTION_HIDE = "com.spike.punkpet.HIDE"
        const val ACTION_SHOW = "com.spike.punkpet.SHOW"
        const val ACTION_SETTINGS = "com.spike.punkpet.SETTINGS"
        const val ACTION_DEMO = "com.spike.punkpet.DEMO"
        const val EXTRA_DEMO = "behavior"
        private const val CHANNEL = "spike_punk"
    }
    private lateinit var wm: WindowManager
    private var mascot: SpikeRigView? = null
    private var mascotParams: WindowManager.LayoutParams? = null
    private var menu: View? = null
    private var menuParams: WindowManager.LayoutParams? = null
    private var physics: SpikePhysics? = null
    private val ui = Handler(Looper.getMainLooper())
    private val rng = Random.Default
    private var running = false
    private var hidden = false
    private var dragging = false
    private var gestureMenuTriggered = false
    private var actionUntil = 0L
    private var nextAction = 0L
    private var lastTick = 0L
    private var lastTouch = 0L
    private var speed = 1f
    private var batteryPct = 100
    private var charging = false
    private var lastCharging = false
    private var touchCount = 0
    private var lastTap = 0L
    private var overrideState: SpikeRigView.State? = null
    private var receiverRegistered = false
    private var batteryRegistered = false
    private val density get() = resources.displayMetrics.density
    private val prefs by lazy { getSharedPreferences("spike", MODE_PRIVATE) }

    private val inputReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_SETTINGS -> updateSettings()
                ACTION_DEMO -> demo(intent.getStringExtra(EXTRA_DEMO) ?: "")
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
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (running && charging && !lastCharging) react(SpikeRigView.State.CHARGED, 1800)
            lastCharging = charging
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Spike · Vida Propia", NotificationManager.IMPORTANCE_LOW)
        )
        startForeground(29, notification())
        val filter = IntentFilter().apply { addAction(ACTION_SETTINGS); addAction(ACTION_DEMO) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(inputReceiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(inputReceiver, filter)
        receiverRegistered = true
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        batteryRegistered = true
    }
    private fun pendingAction(action: String, request: Int): PendingIntent =
        PendingIntent.getService(this, request, Intent(this, SpikeService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun notification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_spike)
            .setContentTitle(if (hidden) "Spike está escondido" else "Spike 4.0 · Vida Propia")
            .setContentText(if (hidden) "Pulsa Mostrar para recuperarlo" else "Mantén pulsado a Spike para abrir el menú")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, if (hidden) "Mostrar" else "Ocultar",
                pendingAction(if (hidden) ACTION_SHOW else ACTION_HIDE, 1)).build())
            .addAction(Notification.Action.Builder(null, "Cerrar", pendingAction(ACTION_STOP, 2)).build())
            .setOngoing(true)
            .build()
    }
    private fun refreshNotification() = getSystemService(NotificationManager::class.java).notify(29, notification())

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_HIDE -> { hideMascot(); return START_NOT_STICKY }
            ACTION_SHOW -> { showMascot(); return START_NOT_STICKY }
        }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        if (!running) showMascot()
        return START_NOT_STICKY
    }
    private fun dimensions(): Pair<Float, Float> {
        val metrics = if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds else null
        return if (metrics != null) Pair(metrics.width().toFloat(), metrics.height().toFloat())
        else Pair(resources.displayMetrics.widthPixels.toFloat(), resources.displayMetrics.heightPixels.toFloat())
    }
    private fun defaultParams(width: Int, height: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; setTitle("Spike") }
    private fun sizePx(): Int = ((78 + prefs.getInt("size", 38) * .75f) * density).roundToInt()
    private fun updateSettings() {
        speed = .55f + prefs.getInt("speed", 50) * .014f
        val p = physics ?: return
        val w = sizePx()
        val h = (w * 1.12f).roundToInt()
        val lp = mascotParams ?: return
        lp.width = w; lp.height = h
        val (screenW, screenH) = dimensions()
        // Engine width and height are immutable: rebuild while retaining position and state.
        physics = SpikePhysics(screenW, screenH, w.toFloat(), h.toFloat()).apply {
            this.speed = this@SpikeService.speed
            reset(p.x, p.y)
        }
        position()
    }
    private fun persist() {
        val p = physics ?: return
        prefs.edit().putFloat("x", p.x.coerceIn(0f, p.maxX))
            .putFloat("y", p.y.coerceIn(0f, p.floorY)).apply()
    }
    private fun showMascot() {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        if (mascot != null) {
            hidden = false
            refreshNotification()
            return
        }
        val w = sizePx()
        val h = (w * 1.12f).roundToInt()
        val (screenW, screenH) = dimensions()
        physics = SpikePhysics(screenW, screenH, w.toFloat(), h.toFloat()).apply {
            speed = .55f + prefs.getInt("speed", 50) * .014f
            reset(prefs.getFloat("x", screenW * .35f), prefs.getFloat("y", screenH * .45f))
        }
        speed = physics!!.speed
        val v = SpikeRigView(this)
        val lp = defaultParams(w, h)
        mascot = v
        mascotParams = lp
        v.setOnTouchListener(touchListener())
        try {
            wm.addView(v, lp)
            hidden = false
            running = true
            lastTick = SystemClock.uptimeMillis()
            nextAction = lastTick + 1700L
            position()
            ui.removeCallbacks(frame)
            ui.post(frame)
            refreshNotification()
        } catch (_: Exception) {
            mascot = null; mascotParams = null
            stopSelf()
        }
    }
    private fun hideMascot() {
        dismissMenu()
        persist()
        mascot?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        mascot = null; mascotParams = null; physics = null
        running = false
        hidden = true
        ui.removeCallbacks(frame)
        refreshNotification()
    }
    private fun position() {
        val p = physics ?: return
        val lp = mascotParams ?: return
        val v = mascot ?: return
        lp.x = p.x.roundToInt(); lp.y = p.y.roundToInt()
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }
    private fun react(state: SpikeRigView.State, durationMs: Long) {
        overrideState = state
        actionUntil = SystemClock.uptimeMillis() + durationMs
        nextAction = actionUntil + 350
    }

    private val frame = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastTick) / 1000f).coerceIn(.001f, .043f)
            lastTick = now
            val p = physics ?: return
            if (!dragging && menu == null) {
                p.advance(dt)
                if (p.mode == SpikePhysics.Mode.REST && now > nextAction) chooseAction(now)
            }
            if (overrideState != null && now > actionUntil) overrideState = null
            val v = mascot
            if (v != null) {
                v.elapsed += dt
                v.state = when {
                    p.mode == SpikePhysics.Mode.DRAG -> SpikeRigView.State.TOUCH
                    p.mode == SpikePhysics.Mode.APPROACH || p.mode == SpikePhysics.Mode.WALK -> SpikeRigView.State.WALK
                    p.mode == SpikePhysics.Mode.GRAB -> SpikeRigView.State.TOUCH
                    p.mode == SpikePhysics.Mode.CLIMB -> SpikeRigView.State.CLIMB
                    p.mode == SpikePhysics.Mode.HANG -> SpikeRigView.State.CLIMB
                    p.mode == SpikePhysics.Mode.LEAP -> SpikeRigView.State.JUMP
                    p.mode == SpikePhysics.Mode.FALL -> SpikeRigView.State.FALL
                    p.mode == SpikePhysics.Mode.LAND -> SpikeRigView.State.LAND
                    p.mode == SpikePhysics.Mode.HIDE || p.mode == SpikePhysics.Mode.PEEK || p.mode == SpikePhysics.Mode.EMERGE -> SpikeRigView.State.HIDE
                    overrideState != null -> overrideState!!
                    else -> SpikeRigView.State.IDLE
                }
                v.facing = when {
                    p.mode == SpikePhysics.Mode.CLIMB || p.mode == SpikePhysics.Mode.GRAB ||
                        p.mode == SpikePhysics.Mode.HANG -> if (p.side == SpikePhysics.Side.RIGHT) 1 else -1
                    p.vx > 0.1f -> 1
                    p.vx < -0.1f -> -1
                    else -> v.facing
                }
                v.rotationDegrees = when (p.mode) {
                    SpikePhysics.Mode.CLIMB, SpikePhysics.Mode.HANG -> if (p.side == SpikePhysics.Side.RIGHT) -10f else 10f
                    SpikePhysics.Mode.FALL -> (p.vx / 20f).coerceIn(-12f,12f)
                    else -> 0f
                }
                v.invalidate()
            }
            position()
            ui.postDelayed(this, 33L)
        }
    }
    private fun chooseAction(now: Long) {
        val p = physics ?: return
        if (batteryPct <= 15 && !charging && rng.nextInt(100) < 70) {
            react(SpikeRigView.State.TIRED, 3600); nextAction = now + 4700; return
        }
        if (now - lastTouch > 55000 && rng.nextInt(100) < 35) {
            react(SpikeRigView.State.SLEEP, 5200); nextAction = now + 5600; return
        }
        val pick = rng.nextInt(100)
        when {
            charging && pick < 12 -> { react(SpikeRigView.State.CHARGED, 1600); nextAction = now + 2100 }
            pick < 32 -> { p.walk(if (rng.nextBoolean()) 1 else -1); nextAction = now + 3600 }
            pick < 55 -> { p.jump(if (rng.nextBoolean()) 1 else -1); nextAction = now + 2800 }
            pick < 77 -> { p.approach(if (rng.nextBoolean()) SpikePhysics.Side.RIGHT else SpikePhysics.Side.LEFT, true); nextAction = now + 7000 }
            pick < 91 -> { p.approach(if (rng.nextBoolean()) SpikePhysics.Side.RIGHT else SpikePhysics.Side.LEFT, false); nextAction = now + 6900 }
            else -> { react(SpikeRigView.State.SIT, 2100); nextAction = now + 2600 }
        }
    }
    private fun demo(which: String) {
        val p = physics ?: return
        if (dragging) return
        dismissMenu()
        when (which) {
            "climb" -> p.approach(if (p.x > p.maxX / 2f) SpikePhysics.Side.RIGHT else SpikePhysics.Side.LEFT, true)
            "hide" -> p.approach(if (p.x > p.maxX / 2f) SpikePhysics.Side.RIGHT else SpikePhysics.Side.LEFT, false)
            "jump" -> { p.reset(p.x, p.floorY); p.jump(1) }
            "land" -> { p.reset(p.x, (p.floorY - 180f * density).coerceAtLeast(0f)); p.drop() }
            "angry" -> react(SpikeRigView.State.ANGRY, 1900)
            "charge" -> react(SpikeRigView.State.CHARGED, 1900)
        }
        nextAction = SystemClock.uptimeMillis() + 7000
    }
    private fun touchListener(): View.OnTouchListener = object : View.OnTouchListener {
        var downX = 0f; var downY = 0f; var originX = 0f; var originY = 0f
        var downTime = 0L; var moved = false
        val longPress = Runnable {
            if (dragging && !moved) {
                gestureMenuTriggered = true
                dragging = false
                openMenu()
            }
        }
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val p = physics ?: return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dismissMenu()
                    downTime = SystemClock.uptimeMillis()
                    downX = e.rawX; downY = e.rawY
                    originX = p.x; originY = p.y
                    moved = false; gestureMenuTriggered = false
                    dragging = true
                    lastTouch = downTime
                    ui.postDelayed(longPress, 650L)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (gestureMenuTriggered) return true
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) > 10 * density || abs(dy) > 10 * density) {
                        moved = true
                        ui.removeCallbacks(longPress)
                    }
                    if (moved) {
                        p.beginDrag()
                        p.dragTo(originX + dx, originY + dy)
                        position()
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    ui.removeCallbacks(longPress)
                    dragging = false
                    lastTouch = SystemClock.uptimeMillis()
                    if (gestureMenuTriggered) return true
                    if (moved) {
                        p.releaseDrag()
                        persist()
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        touchCount = if (lastTouch - lastTap < 1200L) touchCount + 1 else 1
                        lastTap = lastTouch
                        if (touchCount >= 3) {
                            touchCount = 0
                            react(SpikeRigView.State.ANGRY, 1600)
                        } else react(SpikeRigView.State.TOUCH, 950)
                    }
                    return true
                }
            }
            return true
        }
    }
    private fun openMenu() {
        val p = physics ?: return
        if (menu != null) return
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
            background = GradientDrawable().apply {
                setColor(Color.rgb(38, 29, 48))
                cornerRadius = 16f * density
                setStroke((1.5f * density).roundToInt(), Color.rgb(244, 78, 159))
            }
        }
        fun item(title: String, click: () -> Unit) {
            container.addView(TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding((14*density).toInt(), (10*density).toInt(),
                    (14*density).toInt(), (10*density).toInt())
                setOnClickListener { click() }
            })
        }
        item("Volver") { dismissMenu() }
        item("Ocultar Spike") { dismissMenu(); hideMascot() }
        item("Cerrar Spike") { dismissMenu(); stopSelf() }
        val mw = (170 * density).roundToInt()
        val mh = (160 * density).roundToInt()
        val lp = defaultParams(mw, mh)
        lp.x = (p.x + p.width * .5f - mw * .5f).roundToInt().coerceIn(0, (p.screenWidth.toInt() - mw).coerceAtLeast(0))
        lp.y = (p.y - mh).roundToInt().coerceIn(0, (p.screenHeight.toInt() - mh).coerceAtLeast(0))
        try {
            wm.addView(container, lp)
            menu = container
            menuParams = lp
        } catch (_: Exception) {}
    }
    private fun dismissMenu() {
        menu?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        menu = null; menuParams = null
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dismissMenu()
        val p = physics ?: return
        val (w, h) = dimensions()
        p.resize(w, h)
        position()
    }
    override fun onDestroy() {
        dismissMenu()
        persist()
        ui.removeCallbacksAndMessages(null)
        mascot?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        mascot = null
        if (receiverRegistered) unregisterReceiver(inputReceiver)
        if (batteryRegistered) unregisterReceiver(batteryReceiver)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
