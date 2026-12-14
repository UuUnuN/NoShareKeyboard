package com.noshare.keyboard

import org.junit.Assert.*
import org.junit.Test

class SpaceGestureTest {
    private val gesture = SpaceGesture(12f, 9f).apply { start(40f, 20f) }

    @Test fun tapWithJitter() {
        assertEquals(0, gesture.move(51f, 24f))
        assertEquals(0, gesture.move(37f, 19f))
        assertTrue(gesture.finish())
        assertFalse(gesture.finish())
    }

    @Test fun leftDragAndNextTap() {
        assertEquals(-1, gesture.move(28f, 19f))
        assertEquals(-2, gesture.move(10f, 21f))
        assertFalse(gesture.finish())
        gesture.start(5f, 8f)
        assertTrue(gesture.finish())
    }

    @Test fun fastDragOutsideAndReverse() {
        assertEquals(5, gesture.move(88f, 23f))
        assertEquals(0, gesture.move(86f, 28f))
        assertEquals(-2, gesture.move(70f, 40f))
        assertEquals(1, gesture.move(79f, 40f))
        assertFalse(gesture.finish())
    }

    @Test fun slowDragWithJitter() {
        assertEquals(1, gesture.move(52f, 20f))
        for (x in listOf(54, 56, 55, 58, 60)) assertEquals(0, gesture.move(x.toFloat(), 20f))
        assertEquals(1, gesture.move(61f, 20f))
        assertFalse(gesture.finish())
    }

    @Test fun verticalSwipeDoesNotType() {
        assertEquals(0, gesture.move(46f, 34f))
        assertEquals(0, gesture.move(78f, 40f))
        assertFalse(gesture.finish())
    }

    @Test fun cancelledTouchIsIgnored() {
        gesture.cancel()
        assertEquals(0, gesture.move(98f, 20f))
        assertFalse(gesture.finish())
    }
}
