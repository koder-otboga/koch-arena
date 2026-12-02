package com.arenaclash.game.game

import kotlin.math.abs
import kotlin.math.hypot

class Obstacle(val left: Float, val top: Float, val right: Float, val bottom: Float) {

    fun hits(px: Float, py: Float, radius: Float): Boolean {
        val cx = px.coerceIn(left, right)
        val cy = py.coerceIn(top, bottom)
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy < radius * radius
    }

    fun resolveCircle(fighter: Fighter) {
        val cx = fighter.x.coerceIn(left, right)
        val cy = fighter.y.coerceIn(top, bottom)
        var dx = fighter.x - cx
        var dy = fighter.y - cy
        var dist = hypot(dx, dy)

        if (dist == 0f) {
            val toLeft = abs(fighter.x - left)
            val toRight = abs(right - fighter.x)
            val toTop = abs(fighter.y - top)
            val toBottom = abs(bottom - fighter.y)
            val minSide = minOf(toLeft, toRight, toTop, toBottom)
            when (minSide) {
                toLeft -> fighter.x = left - fighter.radius
                toRight -> fighter.x = right + fighter.radius
                toTop -> fighter.y = top - fighter.radius
                else -> fighter.y = bottom + fighter.radius
            }
            return
        }

        if (dist < fighter.radius) {
            dx /= dist
            dy /= dist
            val push = fighter.radius - dist
            fighter.x += dx * push
            fighter.y += dy * push
        }
    }
}
