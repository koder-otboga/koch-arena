package com.arenaclash.game.game

import com.arenaclash.game.data.AttackType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class BotAI(private val bot: Fighter, private val target: Fighter, private val world: GameWorld) {

    private var wanderTimer = 0f
    private var wanderAngle = 0.0

    fun update(dt: Float) {
        if (!bot.alive || !target.alive) return

        val dx = target.x - bot.x
        val dy = target.y - bot.y
        val dist = hypot(dx, dy)
        val desiredRange = when (bot.gameClass.attackType) {
            AttackType.MELEE -> bot.gameClass.attackRange * 0.9f
            AttackType.RANGED -> bot.gameClass.attackRange * 0.7f
        }

        bot.facingAngle = atan2(dy.toDouble(), dx.toDouble())

        var moveX = 0f
        var moveY = 0f

        when {
            dist > desiredRange * 1.15f -> {
                moveX = dx.sign * 1f
                moveY = dy.sign * 1f
            }
            dist < desiredRange * 0.75f -> {
                moveX = -dx.sign * 1f
                moveY = -dy.sign * 1f
            }
            else -> {
                wanderTimer -= dt
                if (wanderTimer <= 0f) {
                    wanderTimer = 1.2f + Random.nextFloat() * 1.4f
                    wanderAngle = Random.nextDouble() * Math.PI * 2
                }
                moveX = cos(wanderAngle).toFloat() * 0.5f
                moveY = sin(wanderAngle).toFloat() * 0.5f
            }
        }

        world.moveFighter(bot, moveX, moveY, dt)

        if (bot.canAttack() && dist <= bot.centerDistanceToAttack + target.radius) {
            world.performAttack(bot, target)
        }
    }
}
