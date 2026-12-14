package com.noshare.keyboard

import kotlin.math.abs

/** Coordinates are relative to the space key, including travel outside its bounds. */
internal class SpaceGesture(private val threshold: Float, private val step: Float) {
    init { require(threshold > 0 && step > 0) }

    private enum class State { IDLE, TAP, DRAG }
    private var state = State.IDLE
    private var originY = 0f
    private var anchor = 0f

    fun start(x: Float, y: Float) {
        state = State.TAP
        anchor = x
        originY = y
    }

    // Signed number of cursor steps. Keep fractional travel across motion events.
    fun move(x: Float, y: Float): Int {
        if (state == State.IDLE) return 0
        if (state == State.TAP) {
            val dx = x - anchor
            val dy = abs(y - originY)
            if (dy >= threshold && dy * 1.5f >= abs(dx)) {
                cancel()
                return 0
            }
            if (abs(dx) < threshold || abs(dx) < dy * 1.5f) return 0
            state = State.DRAG
            val direction = if (dx > 0f) 1 else -1
            anchor += direction * threshold
            return direction + consume(x)
        }
        // Measure from the last emitted step so jitter cannot reset slow drags.
        return consume(x)
    }

    private fun consume(x: Float): Int {
        val steps = ((x - anchor) / step).toInt()
        anchor += steps * step
        return steps
    }

    fun finish(): Boolean {
        val tap = state == State.TAP
        cancel()
        return tap
    }

    fun cancel() { state = State.IDLE }
}
