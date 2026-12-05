package com.spike.punkpet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Spike 5: vector puppet rig.
 * Head, quills, torso, arms and legs are independently transformed at joint pivots.
 * There are no frame swaps. A state defines joint targets; animation blends continuously.
 */
class SpikeRigView(context: Context) : View(context) {
    enum class State {
        IDLE, WALK, JUMP, FALL, SIT, SLEEP, TOUCH, MISCHIEF, WAVE,
        CLIMB, HIDE, CHARGED, TIRED, ANGRY, LAND
    }

    var state: State = State.IDLE
        set(value) {
            if (field != value) {
                field = value
                stateStartedAt = elapsed
            }
        }
    var facing: Int = 1
    var elapsed = 0f
    var rotationDegrees = 0f
    private var stateStartedAt = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val ink = Color.rgb(40, 27, 49)
    private val fur = Color.rgb(67, 45, 70)
    private val lightFur = Color.rgb(109, 66, 94)
    private val cream = Color.rgb(255, 225, 195)
    private val blush = Color.rgb(249, 149, 154)
    private val pink = Color.rgb(248, 64, 150)
    private val pinkLight = Color.rgb(255, 154, 198)
    private val red = Color.rgb(219, 47, 69)
    private val steel = Color.rgb(207, 204, 218)

    private data class Pose(
        val head: Float = 0f, val leftArm: Float = 0f, val rightArm: Float = 0f,
        val leftLeg: Float = 0f, val rightLeg: Float = 0f,
        val torso: Float = 0f, val bounce: Float = 0f,
        val squash: Float = 1f, val eyesClosed: Boolean = false,
        val mouthOpen: Boolean = false
    )
    private var pose = Pose()
    private fun ease(from: Float, to: Float, t: Float) = from + (to - from) * t
    private fun approach(target: Pose, delta: Float): Pose {
        val a = (delta * 9f).coerceIn(0f, 1f)
        return Pose(
            ease(pose.head, target.head, a),
            ease(pose.leftArm, target.leftArm, a),
            ease(pose.rightArm, target.rightArm, a),
            ease(pose.leftLeg, target.leftLeg, a),
            ease(pose.rightLeg, target.rightLeg, a),
            ease(pose.torso, target.torso, a),
            ease(pose.bounce, target.bounce, a),
            ease(pose.squash, target.squash, a),
            target.eyesClosed, target.mouthOpen
        )
    }
    private var lastVisualTime = 0f
    private fun target(): Pose {
        val t = elapsed
        val s = sin(t * 12f)
        return when (state) {
            State.WALK -> Pose(head = 2f * sin(t * 5f), leftArm = -17f * s, rightArm = 17f * s,
                leftLeg = 27f * s, rightLeg = -27f * s, bounce = abs(s) * -3f)
            State.MISCHIEF -> Pose(head = -5f, leftArm = -35f * s, rightArm = 35f * s,
                leftLeg = 42f * s, rightLeg = -42f * s, torso = 8f, bounce = -5f * abs(s))
            State.CLIMB -> Pose(head = -12f, torso = 7f,
                leftArm = 150f + 32f * s, rightArm = 150f - 32f * s,
                leftLeg = 25f + 28f * s, rightLeg = -25f - 28f * s,
                bounce = -2f * s)
            State.JUMP -> Pose(head = -10f, leftArm = 145f, rightArm = 145f,
                leftLeg = 28f, rightLeg = -28f, squash = 1.09f, mouthOpen = true)
            State.FALL -> Pose(head = 10f, leftArm = 75f, rightArm = 75f,
                leftLeg = -20f, rightLeg = 20f, squash = 1.07f, mouthOpen = true)
            State.LAND -> Pose(head = 9f, leftArm = -40f, rightArm = -40f,
                leftLeg = 35f, rightLeg = -35f, torso = 10f, bounce = 9f, squash = .83f)
            State.WAVE -> Pose(head = -7f, rightArm = 155f + sin(t * 13f) * 18f, leftArm = -12f)
            State.TOUCH -> Pose(head = -10f, leftArm = 42f, rightArm = 42f, mouthOpen = true)
            State.ANGRY -> Pose(head = 12f, leftArm = -58f, rightArm = -58f,
                leftLeg = 9f * s, rightLeg = -9f * s, mouthOpen = true)
            State.CHARGED -> Pose(head = -12f, leftArm = 160f + sin(t * 17f) * 12f,
                rightArm = 160f - sin(t * 17f) * 12f, bounce = -6f * abs(s), mouthOpen = true)
            State.TIRED -> Pose(head = 15f, leftArm = -12f, rightArm = -12f, torso = 8f, eyesClosed = true)
            State.SLEEP -> Pose(head = 23f, leftArm = 8f, rightArm = -8f, torso = 13f, eyesClosed = true)
            State.SIT -> Pose(head = -4f, leftLeg = 55f, rightLeg = -55f, bounce = 9f)
            State.HIDE -> Pose(head = -13f, rightArm = 25f, leftArm = 25f, torso = 10f)
            else -> Pose(head = sin(t * 2.4f) * 3f, rightArm = 2f * sin(t * 2f),
                bounce = -2f * sin(t * 2f))
        }
    }
    private fun fill(color: Int) { paint.color = color; paint.style = Paint.Style.FILL }
    private fun ellipse(c: Canvas, color: Int, x1: Float, y1: Float, x2: Float, y2: Float) {
        fill(color); c.drawOval(x1, y1, x2, y2, paint)
    }
    private fun line(c: Canvas, color: Int, x: Float, y: Float, xx: Float, yy: Float, width: Float) {
        fill(color); paint.style = Paint.Style.STROKE; paint.strokeWidth = width
        c.drawLine(x, y, xx, yy, paint); paint.style = Paint.Style.FILL
    }
    private fun path(c: Canvas, color: Int, vararg points: Float) {
        val p = Path()
        p.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) p.lineTo(points[i], points[i+1])
        p.close(); fill(color); c.drawPath(p, paint)
    }
    private inline fun pivot(c: Canvas, x: Float, y: Float, angle: Float, block: () -> Unit) {
        c.save(); c.rotate(angle, x, y); block(); c.restore()
    }
    private fun leg(c: Canvas, x: Float, angle: Float) = pivot(c, x, 159f, angle) {
        ellipse(c, ink, x - 13f, 151f, x + 13f, 205f)
        ellipse(c, fur, x - 9f, 156f, x + 8f, 192f)
        ellipse(c, ink, x - 16f, 189f, x + 20f, 214f)
        ellipse(c, red, x - 13f, 196f, x + 17f, 204f)
        line(c, steel, x - 7f, 194f, x + 5f, 194f, 2.6f)
    }
    private fun arm(c: Canvas, x: Float, angle: Float) = pivot(c, x, 122f, angle) {
        ellipse(c, ink, x - 13f, 118f, x + 13f, 168f)
        ellipse(c, fur, x - 9f, 124f, x + 9f, 157f)
        ellipse(c, cream, x - 14f, 154f, x + 14f, 175f)
        ellipse(c, blush, x - 8f, 158f, x - 3f, 164f)
    }
    private fun torso(c: Canvas) = pivot(c, 100f, 140f, pose.torso) {
        ellipse(c, ink, 62f, 109f, 138f, 184f)
        ellipse(c, Color.rgb(51, 47, 66), 67f, 111f, 133f, 178f)
        path(c, red, 81f, 111f, 119f, 111f, 104f, 150f, 92f, 145f)
        path(c, cream, 92f, 120f, 110f, 122f, 104f, 147f)
        line(c, steel, 111f, 144f, 111f, 170f, 2.5f)
        ellipse(c, steel, 108f, 154f, 115f, 161f)
        ellipse(c, steel, 75f, 139f, 81f, 145f)
        ellipse(c, steel, 119f, 139f, 125f, 145f)
        line(c, steel, 78f, 168f, 124f, 174f, 4f)
    }
    private fun head(c: Canvas) = pivot(c, 99f, 105f, pose.head) {
        // Rear quills: these are attached to the head joint, not full-frame artwork.
        path(c, ink, 63f, 98f, 22f, 87f, 39f, 74f, 12f, 56f, 49f, 61f,
            29f, 36f, 62f, 42f, 57f, 15f, 83f, 33f, 100f, 14f, 117f, 32f,
            149f, 18f, 143f, 47f, 173f, 36f, 156f, 66f, 177f, 76f, 145f, 98f)
        path(c, lightFur, 49f, 76f, 31f, 63f, 67f, 58f, 69f, 40f,
            89f, 48f, 107f, 39f, 134f, 51f, 153f, 68f, 142f, 93f)
        // Punk mohawk follows the head, independently from the body.
        path(c, ink, 63f, 58f, 54f, 22f, 75f, 40f, 88f, 7f,
            106f, 31f, 126f, 10f, 132f, 39f, 153f, 28f,
            143f, 67f, 109f, 77f)
        path(c, pink, 70f, 58f, 63f, 33f, 79f, 47f, 90f, 16f,
            106f, 41f, 123f, 20f, 127f, 49f, 146f, 39f, 134f, 70f)
        path(c, pinkLight, 94f, 48f, 97f, 30f, 105f, 48f, 119f, 37f, 115f, 58f)
        ellipse(c, ink, 43f, 72f, 73f, 108f)
        ellipse(c, blush, 49f, 77f, 67f, 98f)
        ellipse(c, ink, 133f, 73f, 162f, 107f)
        ellipse(c, blush, 139f, 78f, 155f, 98f)
        ellipse(c, ink, 43f, 65f, 158f, 149f)
        ellipse(c, cream, 47f, 68f, 153f, 143f)
        ellipse(c, blush, 57f, 108f, 78f, 120f)
        ellipse(c, blush, 125f, 108f, 147f, 120f)
        if (pose.eyesClosed) {
            line(c, ink, 75f, 102f, 87f, 102f, 3.5f)
            line(c, ink, 115f, 102f, 127f, 102f, 3.5f)
        } else {
            ellipse(c, ink, 75f, 96f, 87f, 111f)
            ellipse(c, ink, 115f, 96f, 127f, 111f)
            ellipse(c, Color.WHITE, 78f, 98f, 82f, 102f)
            ellipse(c, Color.WHITE, 118f, 98f, 122f, 102f)
        }
        ellipse(c, ink, 96f, 111f, 110f, 120f)
        if (pose.mouthOpen) ellipse(c, red, 98f, 123f, 112f, 133f)
        else line(c, red, 98f, 127f, 112f, 127f, 3f)
        // Bandage, earring and scarf are separate features anchored to the head.
        pivot(c, 65f, 117f, -23f) {
            fill(Color.rgb(228, 182, 136))
            c.drawRoundRect(RectF(53f, 114f, 73f, 122f), 3f, 3f, paint)
        }
        line(c, steel, 153f, 100f, 158f, 114f, 3f)
        path(c, red, 76f, 139f, 126f, 139f, 120f, 152f, 87f, 153f)
        path(c, red, 121f, 143f, 139f, 163f, 122f, 159f, 114f, 148f)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val delta = (elapsed - lastVisualTime).coerceIn(0f, .05f)
        lastVisualTime = elapsed
        pose = approach(target(), delta)
        val scale = minOf(width / 200f, height / 230f)
        canvas.save()
        canvas.translate((width - 200f * scale) / 2f, (height - 230f * scale) / 2f)
        canvas.scale(scale, scale)
        canvas.translate(100f, 125f + pose.bounce)
        canvas.scale(1f / pose.squash, pose.squash)
        canvas.rotate(rotationDegrees)
        canvas.scale(if (facing < 0) -1f else 1f, 1f)
        canvas.translate(-100f, -125f)
        ellipse(canvas, 0x33231A29, 66f, 212f, 133f, 221f)
        leg(canvas, 77f, pose.leftLeg)
        leg(canvas, 121f, pose.rightLeg)
        arm(canvas, 62f, pose.leftArm)
        arm(canvas, 138f, -pose.rightArm)
        torso(canvas)
        head(canvas)
        canvas.restore()
    }
}
