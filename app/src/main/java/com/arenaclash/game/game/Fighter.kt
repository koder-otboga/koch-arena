package com.arenaclash.game.game

import com.arenaclash.game.data.EquipmentStats
import com.arenaclash.game.data.GameClass
import kotlin.math.hypot

class Fighter(
    val gameClass: GameClass,
    val isPlayer: Boolean,
    var x: Float,
    var y: Float,
    val radius: Float,
    val maxHp: Int,
    val damage: Int
) {
    var hp = maxHp
        private set

    var facingAngle = if (isPlayer) -Math.PI / 2 else Math.PI / 2
    var attackCooldownLeft = 0f
    var attackAnimLeft = 0f
    var hitFlashLeft = 0f
    var alive = true
        private set

    val centerDistanceToAttack: Float
        get() = gameClass.attackRange + radius * 2f

    fun takeDamage(amount: Int) {
        if (!alive) return
        hp = (hp - amount).coerceAtLeast(0)
        hitFlashLeft = HIT_FLASH_SECONDS
        if (hp <= 0) alive = false
    }

    fun canAttack(): Boolean = alive && attackCooldownLeft <= 0f

    fun tickTimers(dt: Float) {
        attackCooldownLeft = (attackCooldownLeft - dt).coerceAtLeast(0f)
        attackAnimLeft = (attackAnimLeft - dt).coerceAtLeast(0f)
        hitFlashLeft = (hitFlashLeft - dt).coerceAtLeast(0f)
    }

    fun distanceTo(other: Fighter): Float = hypot(other.x - x, other.y - y)

    fun inAttackRange(other: Fighter): Boolean {
        val dx = other.x - x
        val dy = other.y - y
        return hypot(dx, dy) <= centerDistanceToAttack + other.radius
    }

    companion object {
        const val HIT_FLASH_SECONDS = 0.15f
        const val RADIUS = 34f

        fun create(gameClass: GameClass, stats: EquipmentStats, isPlayer: Boolean): Fighter {
            return Fighter(
                gameClass = gameClass,
                isPlayer = isPlayer,
                x = if (isPlayer) SpawnPoints.PLAYER_X else SpawnPoints.ENEMY_X,
                y = if (isPlayer) SpawnPoints.PLAYER_Y else SpawnPoints.ENEMY_Y,
                radius = RADIUS,
                maxHp = gameClass.maxHp + stats.hpBonus,
                damage = gameClass.damage + stats.damageBonus
            )
        }
    }
}
