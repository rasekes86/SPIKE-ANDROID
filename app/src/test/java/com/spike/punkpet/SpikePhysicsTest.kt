package com.spike.punkpet

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SpikePhysicsTest {
    private fun model() = SpikePhysics(1080f, 2400f, 150f, 170f).apply { reset(450f, 2230f) }

    @Test fun approachRightReachesTrueDeviceEdgeBeforeGrabbing() {
        val p = model()
        p.approach(SpikePhysics.Side.RIGHT, true)
        repeat(400) { if (p.mode == SpikePhysics.Mode.APPROACH) p.advance(.03f) }
        assertEquals(SpikePhysics.Mode.GRAB, p.mode)
        assertEquals(930f, p.x, .1f)
        repeat(30) { p.advance(.03f) }
        assertEquals(SpikePhysics.Mode.CLIMB, p.mode)
        assertEquals(930f, p.x, .1f)
    }
    @Test fun leftSideCannotCreateInteriorClimbingWall() {
        val p = model()
        p.approach(SpikePhysics.Side.LEFT, true)
        repeat(300) { if (p.mode == SpikePhysics.Mode.APPROACH) p.advance(.03f) }
        assertEquals(SpikePhysics.Mode.GRAB, p.mode)
        assertEquals(0f, p.x, .1f)
        repeat(15) { p.advance(.03f) }
        assertEquals(SpikePhysics.Mode.CLIMB, p.mode)
        assertEquals(0f, p.x, .1f)
    }
    @Test fun jumpHasAscendingFallingAndLandingPhases() {
        val p = model()
        p.jump(1)
        var ascended = false
        var fallen = false
        var landed = false
        repeat(180) {
            if (p.mode == SpikePhysics.Mode.LEAP) ascended = true
            if (p.mode == SpikePhysics.Mode.FALL) fallen = true
            if (p.mode == SpikePhysics.Mode.LAND) landed = true
            p.advance(.03f)
        }
        assertTrue(ascended)
        assertTrue(fallen)
        assertTrue(landed)
        assertEquals(p.floorY, p.y, .1f)
    }
    @Test fun dragReleaseRestoresGravityWithoutTeleport() {
        val p = model()
        p.beginDrag()
        p.dragTo(240f, 650f)
        p.releaseDrag()
        assertEquals(650f, p.y, .1f)
        p.advance(.03f)
        assertTrue(p.y > 650f)
    }
    @Test fun hideKeepsPartVisibleThenReturns() {
        val p = model()
        p.approach(SpikePhysics.Side.RIGHT, false)
        var peeked = false
        repeat(450) {
            p.advance(.03f)
            if (p.mode == SpikePhysics.Mode.PEEK) peeked = true
        }
        assertTrue(peeked)
        assertTrue(p.x <= p.maxX + p.width)
        assertTrue(p.x >= 0f)
    }
    @Test fun screenResizeClampsToPhysicalBounds() {
        val p = model()
        p.resize(360f, 720f)
        assertTrue(p.x in 0f..p.maxX)
        assertTrue(p.y in 0f..p.floorY)
    }
}
