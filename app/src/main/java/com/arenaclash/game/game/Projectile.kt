package com.arenaclash.game.game

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class Projectile(
    var x: Float,
    var y: Float,
    angle: Double,
    val speed: Float,
    val damage: Int,
    val radius: Float,
    val color: Int,
    val fromPlayer: Boolean
) {
    private val vx = (cos(angle) * speed).toFloat()
    private val vy = (sin(angle) * speed).toFloat()
    var alive = true
        private set

    fun update(dt: Float, world: GameWorld) {
        x += vx * dt
        y += vy * dt

        if (x < 0 || x > world.arenaWidth || y < 0 || y > world.arenaHeight) {
            alive = false
            return
        }

        for (obstacle in world.obstacles) {
            if (obstacle.hits(x, y, radius)) {
                alive = false
                return
            }
        }

        val target = if (fromPlayer) world.enemy else world.player
        if (target.alive && hypot(target.x - x, target.y - y) <= target.radius + radius) {
            target.takeDamage(damage)
            alive = false
        }
    }
}
