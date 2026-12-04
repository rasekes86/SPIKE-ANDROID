package com.spike.punkpet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View

/**
 * Spike v2: real chibi punk hedgehog art, not procedurally drawn.
 * Source atlas: 6 columns x 3 rows, 64x64 px per pose.
 * Lightweight enough for a transparent floating Android overlay.
 */
class SpikeView(context: Context) : View(context) {
    enum class State { IDLE, WALK, JUMP, SIT, SLEEP, TOUCH, MISCHIEF, WAVE }

    var state = State.IDLE
        set(value) {
            if (field != value) {
                field = value
                stateStartedAt = elapsed
            }
            invalidate()
        }
    var facing = 1
    var elapsed = 0f
    private var stateStartedAt = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        isDither = true
    }
    private val atlas: Bitmap? = try {
        context.assets.open("sprites/spike_atlas.png").use {
            BitmapFactory.decodeStream(it)
        }
    } catch (_: Exception) { null }

    private val sequences: Map<State, IntArray> = mapOf(
        State.IDLE to intArrayOf(0, 1, 2, 3),
        State.WALK to intArrayOf(4, 5, 6, 7),
        State.JUMP to intArrayOf(8, 9, 10),
        State.SIT to intArrayOf(11),
        State.SLEEP to intArrayOf(12, 13),
        State.TOUCH to intArrayOf(14, 15, 16),
        State.MISCHIEF to intArrayOf(4, 6, 5, 7),
        State.WAVE to intArrayOf(17)
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val image = atlas ?: return
        val frames = sequences[state] ?: return
        val frameSeconds = when (state) {
            State.WALK, State.MISCHIEF -> 0.13f
            State.JUMP -> 0.23f
            State.SLEEP -> 0.90f
            State.TOUCH -> 0.28f
            State.SIT -> 0.8f
            State.WAVE -> 0.25f
            else -> 0.47f
        }
        val tick = ((elapsed - stateStartedAt).coerceAtLeast(0f) / frameSeconds).toInt()
        val frame = frames[tick % frames.size]
        val cellWidth = image.width / 6
        val cellHeight = image.height / 3
        val left = (frame % 6) * cellWidth
        val top = (frame / 6) * cellHeight
        val src = Rect(left, top, left + cellWidth, top + cellHeight)
        val dest = RectF(0f, 0f, width.toFloat(), height.toFloat())

        canvas.save()
        if (facing < 0) canvas.scale(-1f, 1f, width / 2f, height / 2f)
        canvas.drawBitmap(image, src, dest, paint)
        canvas.restore()
    }
}
