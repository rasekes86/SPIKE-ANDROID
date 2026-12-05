package com.spike.punkpet

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic 2D screen-edge model, coordinates expressed in pixels.
 * Coordinates are the bounds of the mascot window, never decorative sprite lines.
 */
class SpikePhysics(
    var screenWidth: Float,
    var screenHeight: Float,
    val width: Float,
    val height: Float
) {
    enum class Mode { REST, WALK, APPROACH, GRAB, CLIMB, HANG, LEAP, FALL, LAND, HIDE, PEEK, EMERGE, DRAG }
    enum class Side { LEFT, RIGHT }
    var mode = Mode.REST
    var side = Side.RIGHT
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var time = 0f
    var modeTime = 0f
    var speed = 1f
    var climbingRequested = true
    val maxX get() = max(0f, screenWidth - width)
    val floorY get() = max(0f, screenHeight - height)
    val gravity = 1700f

    fun reset(px: Float, py: Float) {
        x = px.coerceIn(0f, maxX)
        y = py.coerceIn(0f, floorY)
        vx = 0f; vy = 0f
        transition(if (y < floorY - 1f) Mode.FALL else Mode.REST)
    }
    fun resize(w: Float, h: Float) {
        screenWidth = w; screenHeight = h
        x = x.coerceIn(0f, maxX)
        y = y.coerceIn(0f, floorY)
    }
    fun transition(next: Mode) {
        mode = next
        modeTime = 0f
        when (next) {
            Mode.REST, Mode.LAND, Mode.GRAB, Mode.HANG, Mode.HIDE, Mode.PEEK -> { vx = 0f; vy = 0f }
            else -> Unit
        }
    }
    fun approach(nextSide: Side, climb: Boolean) {
        side = nextSide
        climbingRequested = climb
        vx = if (side == Side.RIGHT) 165f * speed else -165f * speed
        transition(Mode.APPROACH)
    }
    fun walk(direction: Int) {
        vx = (if (direction >= 0) 96f else -96f) * speed
        transition(Mode.WALK)
    }
    fun jump(direction: Int) {
        // You can jump only from the floor or when hanging to a real edge.
        vx = (if (direction >= 0) 115f else -115f) * speed
        vy = -680f
        transition(Mode.LEAP)
    }
    fun drop() {
        vy = max(20f, vy)
        transition(Mode.FALL)
    }
    fun beginDrag() = transition(Mode.DRAG)
    fun dragTo(px: Float, py: Float) {
        x = px.coerceIn(0f, maxX)
        y = py.coerceIn(0f, floorY)
    }
    fun releaseDrag() {
        vx = 0f
        vy = 70f
        transition(Mode.FALL)
    }
    fun advance(delta: Float) {
        val dt = delta.coerceIn(0f, 0.045f)
        if (dt <= 0f) return
        time += dt
        modeTime += dt
        when (mode) {
            Mode.REST, Mode.DRAG -> Unit
            Mode.WALK -> {
                x += vx * dt
                if (x <= 0f || x >= maxX) {
                    x = x.coerceIn(0f, maxX)
                    vx = -vx
                }
                if (modeTime > 3.2f) transition(Mode.REST)
            }
            Mode.APPROACH -> {
                val goal = if (side == Side.RIGHT) maxX else 0f
                val advance = 165f * speed * dt
                val distance = goal - x
                if (abs(distance) <= advance + .5f) {
                    x = goal
                    transition(Mode.GRAB)
                } else x += if (distance > 0) advance else -advance
            }
            Mode.GRAB -> {
                x = if (side == Side.RIGHT) maxX else 0f
                if (modeTime >= .27f) transition(if (climbingRequested) Mode.CLIMB else Mode.HIDE)
            }
            Mode.CLIMB -> {
                x = if (side == Side.RIGHT) maxX else 0f
                y = max(0f, y - 116f * speed * dt)
                if (y <= 1f || modeTime >= 2.8f) transition(Mode.HANG)
            }
            Mode.HANG -> {
                x = if (side == Side.RIGHT) maxX else 0f
                if (modeTime >= .65f) {
                    vx = if (side == Side.RIGHT) -115f else 115f
                    vy = -175f
                    transition(Mode.LEAP)
                }
            }
            Mode.LEAP, Mode.FALL -> {
                x += vx * dt
                vy += gravity * dt
                y += vy * dt
                if (mode == Mode.LEAP && vy >= 0f) transition(Mode.FALL)
                if (x <= 0f || x >= maxX) {
                    x = x.coerceIn(0f, maxX)
                    vx *= -.25f
                }
                if (y <= 0f) { y = 0f; vy = max(vy, 45f) }
                if (y >= floorY) {
                    y = floorY
                    transition(Mode.LAND)
                }
            }
            Mode.LAND -> if (modeTime >= .42f) transition(Mode.REST)
            Mode.HIDE -> {
                // Screen clips the overlay itself. Keep at least 35% visible for touch.
                val target = if (side == Side.RIGHT) screenWidth - width * .35f else -width * .65f
                val step = 120f * speed * dt
                x += (target - x).coerceIn(-step, step)
                if (abs(target - x) <= .8f) transition(Mode.PEEK)
            }
            Mode.PEEK -> if (modeTime >= 1.8f) transition(Mode.EMERGE)
            Mode.EMERGE -> {
                val target = if (side == Side.RIGHT) maxX else 0f
                val step = 130f * speed * dt
                x += (target - x).coerceIn(-step, step)
                if (abs(target - x) <= .8f) {
                    x = target
                    transition(Mode.REST)
                }
            }
        }
    }
}
