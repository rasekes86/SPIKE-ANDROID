package com.spike.punkpet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View

/** Spike's real 18+32 transparent sprites. The walls are screen boundaries, never artwork. */
class SpikeView(context: Context) : View(context) {
    enum class State {
        IDLE, WALK, JUMP, FALL, SIT, SLEEP, TOUCH, MISCHIEF, WAVE,
        CLIMB, HIDE, CHARGED, TIRED, ANGRY, LAND
    }
    var state = State.IDLE
        set(value) {
            if (field != value) { field = value; stateStartedAt = elapsed }
            invalidate()
        }
    var facing = 1
    var rotationDegrees = 0f
    var animationIntensity = 1f
    var elapsed = 0f
    private var stateStartedAt = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { isDither = true }
    private val original: Bitmap? = try {
        context.assets.open("sprites/spike_atlas.png").use(BitmapFactory::decodeStream)
    } catch (_: Exception) { null }
    private val newArt: Bitmap? = try {
        context.assets.open("sprites/spike_v31_atlas.png").use(BitmapFactory::decodeStream)
    } catch (_: Exception) { null }

    private val oldFrames = mapOf(
        State.IDLE to intArrayOf(0, 1, 2, 3),
        State.WALK to intArrayOf(4, 5, 6, 7),
        State.JUMP to intArrayOf(8, 9),
        State.SIT to intArrayOf(11),
        State.SLEEP to intArrayOf(12, 13),
        State.TOUCH to intArrayOf(14, 15, 16),
        State.MISCHIEF to intArrayOf(4, 6, 5, 7),
        State.WAVE to intArrayOf(17)
    )
    // These are actual distinct sequences; a fall uses airborne poses, then landing impact.
    private val newFrames = mapOf(
        State.FALL to intArrayOf(9, 10),
        State.CLIMB to intArrayOf(18, 19, 20, 19),
        State.HIDE to intArrayOf(21, 22),
        State.CHARGED to intArrayOf(16, 17, 26, 27),
        State.TIRED to intArrayOf(24, 25),
        State.ANGRY to intArrayOf(28, 29),
        State.LAND to intArrayOf(30, 8, 30)
    )
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val isExtended = newArt != null && newFrames.containsKey(state)
        val image = (if (isExtended) newArt else original) ?: return
        val frames = (if (isExtended) newFrames[state] else oldFrames[state]) ?: return
        val seconds = when (state) {
            State.WALK, State.MISCHIEF -> .14f
            State.CLIMB -> .16f
            State.JUMP, State.FALL -> .19f
            State.LAND -> .15f
            State.HIDE -> .48f
            State.CHARGED, State.ANGRY -> .20f
            State.TOUCH -> .23f
            State.SLEEP, State.TIRED -> .75f
            else -> .38f
        }
        val frame = frames[((elapsed - stateStartedAt).coerceAtLeast(0f) / seconds).toInt() % frames.size]
        val cols = if (isExtended) 8 else 6
        val rows = if (isExtended) 4 else 3
        val cellW = image.width / cols
        val cellH = image.height / rows
        val left = (frame % cols) * cellW
        val top = (frame / cols) * cellH
        val src = Rect(left, top, left + cellW, top + cellH)
        val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.save()
        val t = (elapsed - stateStartedAt).coerceAtLeast(0f)
        // Continuous pose blending over traditional frames: squash, stretch and idle breathing.
        val squash = when (state) {
            State.LAND -> 0.84f + 0.16f * (t / .42f).coerceIn(0f, 1f)
            State.JUMP -> 1.07f
            State.FALL -> 1.04f
            State.WALK, State.MISCHIEF -> 1f + .035f * kotlin.math.sin(elapsed * 15f)
            State.IDLE -> 1f + .018f * kotlin.math.sin(elapsed * 2.5f)
            else -> 1f
        }
        val sw = (1f / squash).coerceIn(.86f, 1.2f)
        canvas.scale(sw, squash, width / 2f, height * .92f)
        canvas.rotate(rotationDegrees, width / 2f, height / 2f)
        if (facing < 0) canvas.scale(-1f, 1f, width / 2f, height / 2f)
        canvas.drawBitmap(image, src, dst, paint)
        canvas.restore()
    }
}