package com.arenaclash.game.game

import kotlin.math.hypot

class Joystick(
    var baseX: Float,
    var baseY: Float,
    val baseRadius: Float,
    val knobRadius: Float
) {
    var pointerId: Int = -1
    var knobX = baseX
        private set
    var knobY = baseY
        private set

    val isActive: Boolean
        get() = pointerId != -1

    val dirX: Float
        get() {
            val dx = knobX - baseX
            val dy = knobY - baseY
            val len = hypot(dx, dy)
            return if (len > 1f) dx / len else 0f
        }

    val dirY: Float
        get() {
            val dx = knobX - baseX
            val dy = knobY - baseY
            val len = hypot(dx, dy)
            return if (len > 1f) dy / len else 0f
        }

    fun reposition(newBaseX: Float, newBaseY: Float) {
        baseX = newBaseX
        baseY = newBaseY
        stop()
    }

    fun start(pointerId: Int, x: Float, y: Float) {
        this.pointerId = pointerId
        drag(x, y)
    }

    fun drag(x: Float, y: Float) {
        val dx = x - baseX
        val dy = y - baseY
        val len = hypot(dx, dy)
        if (len <= baseRadius) {
            knobX = x
            knobY = y
        } else {
            knobX = baseX + dx / len * baseRadius
            knobY = baseY + dy / len * baseRadius
        }
    }

    fun stop() {
        pointerId = -1
        knobX = baseX
        knobY = baseY
    }
}
