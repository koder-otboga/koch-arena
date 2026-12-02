package com.arenaclash.game.game

import com.arenaclash.game.data.AttackType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

object SpawnPoints {
    const val PLAYER_X = 500f
    const val PLAYER_Y = 1250f
    const val ENEMY_X = 500f
    const val ENEMY_Y = 250f
}

class GameWorld(
    val arenaWidth: Float,
    val arenaHeight: Float,
    val player: Fighter,
    val enemy: Fighter,
    val obstacles: List<Obstacle>,
    private val battleDurationSeconds: Float
) {
    val projectiles = ArrayList<Projectile>()
    val botAI = BotAI(enemy, player, this)

    var timeLeft = battleDurationSeconds
        private set
    var isOver = false
        private set

    private val attackAnimDuration = 0.18f

    fun update(dt: Float, moveX: Float, moveY: Float, wantAttack: Boolean, faceTowardEnemyWhenIdle: Boolean) {
        if (isOver) return

        timeLeft -= dt
        if (timeLeft <= 0f) {
            timeLeft = 0f
            isOver = true
            return
        }

        player.tickTimers(dt)
        enemy.tickTimers(dt)

        if (player.alive) {
            val moving = moveX != 0f || moveY != 0f
            if (moving) {
                player.facingAngle = atan2(moveY.toDouble(), moveX.toDouble())
                moveFighter(player, moveX, moveY, dt)
            } else if (faceTowardEnemyWhenIdle && enemy.alive) {
                player.facingAngle = atan2((enemy.y - player.y).toDouble(), (enemy.x - player.x).toDouble())
            }
        }

        if (enemy.alive) {
            botAI.update(dt)
        }

        if (wantAttack && player.alive && player.canAttack() && enemy.alive) {
            performAttack(player, enemy)
        }

        val iterator = projectiles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.update(dt, this)
            if (!p.alive) iterator.remove()
        }

        if (!player.alive || !enemy.alive) {
            isOver = true
        }
    }

    fun moveFighter(fighter: Fighter, dirX: Float, dirY: Float, dt: Float) {
        val len = sqrt(dirX * dirX + dirY * dirY)
        if (len < 0.0001f) return
        val nx = dirX / len
        val ny = dirY / len
        fighter.x += nx * fighter.gameClass.speed * dt
        fighter.y += ny * fighter.gameClass.speed * dt

        fighter.x = fighter.x.coerceIn(fighter.radius, arenaWidth - fighter.radius)
        fighter.y = fighter.y.coerceIn(fighter.radius, arenaHeight - fighter.radius)

        for (obstacle in obstacles) {
            obstacle.resolveCircle(fighter)
        }

        val other = if (fighter.isPlayer) enemy else player
        val dx = fighter.x - other.x
        val dy = fighter.y - other.y
        val dist = hypot(dx, dy)
        val minDist = fighter.radius + other.radius
        if (dist in 0.0001f..minDist) {
            val push = (minDist - dist) / 2f
            fighter.x += dx / dist * push
            fighter.y += dy / dist * push
            other.x -= dx / dist * push
            other.y -= dy / dist * push
        }
    }

    fun performAttack(attacker: Fighter, target: Fighter) {
        attacker.attackCooldownLeft = attacker.gameClass.attackCooldownMs / 1000f
        attacker.attackAnimLeft = attackAnimDuration
        when (attacker.gameClass.attackType) {
            AttackType.MELEE -> {
                if (attacker.inAttackRange(target)) {
                    target.takeDamage(attacker.damage)
                }
            }
            AttackType.RANGED -> {
                val angle = atan2((target.y - attacker.y).toDouble(), (target.x - attacker.x).toDouble())
                projectiles.add(
                    Projectile(
                        x = attacker.x + cos(angle).toFloat() * (attacker.radius + 10f),
                        y = attacker.y + sin(angle).toFloat() * (attacker.radius + 10f),
                        angle = angle,
                        speed = attacker.gameClass.projectileSpeed,
                        damage = attacker.damage,
                        radius = 9f,
                        color = attacker.gameClass.color,
                        fromPlayer = attacker.isPlayer
                    )
                )
            }
        }
    }
}
