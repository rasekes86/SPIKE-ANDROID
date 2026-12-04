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
    enum class State { IDLE, WALK, JUMP, SIT, SLEEP, TOUCH, MISCHIEF, WAVE, CLIMB, HIDE, CHARGED, TIRED, ANGRY, LAND }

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

    private val extendedAtlas: Bitmap? = try {
        context.assets.open("sprites/spike_v31_atlas.png").use {
            BitmapFactory.decodeStream(it)
        }
    } catch (_: Exception) { null }

    // 32 illustrated 3.1 poses, 8 columns × 4 rows. Atlas v2 remains unchanged.
    private val extendedSequences: Map<State, IntArray> = mapOf(
        State.CLIMB to intArrayOf(18, 19, 20, 19),
        State.HIDE to intArrayOf(21, 22, 21, 22),
        State.CHARGED to intArrayOf(16, 17, 26, 27),
        State.TIRED to intArrayOf(24, 25, 24),
        State.ANGRY to intArrayOf(15, 28, 29),
        State.LAND to intArrayOf(8, 30)
    )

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
        val special = extendedAtlas != null && extendedSequences.containsKey(state)
        val image = (if (special) extendedAtlas else atlas) ?: return
        val frames = (if (special) extendedSequences[state] else sequences[state]) ?: return
        val frameSeconds = when (state) {
            State.WALK, State.MISCHIEF -> 0.13f
            State.JUMP -> 0.23f
            State.SLEEP -> 0.90f
            State.TOUCH -> 0.28f
            State.SIT -> 0.8f
            State.WAVE, State.CHARGED -> 0.25f
            State.CLIMB -> 0.17f
            State.HIDE -> 0.75f
            State.TIRED -> 0.95f
            State.ANGRY -> 0.19f
            State.LAND -> 0.13f
            else -> 0.47f
        }
        val tick = ((elapsed - stateStartedAt).coerceAtLeast(0f) / frameSeconds).toInt()
        val frame = frames[tick % frames.size]
        val columns = if (special) 8 else 6
        val rows = if (special) 4 else 3
        val cellWidth = image.width / columns
        val cellHeight = image.height / rows
        val left = (frame % columns) * cellWidth
        val top = (frame / columns) * cellHeight
        val src = Rect(left, top, left + cellWidth, top + cellHeight)
        val dest = RectF(0f, 0f, width.toFloat(), height.toFloat())

        canvas.save()
        if (facing < 0) canvas.scale(-1f, 1f, width / 2f, height / 2f)
        canvas.drawBitmap(image, src, dest, paint)
        canvas.restore()
    }
}
