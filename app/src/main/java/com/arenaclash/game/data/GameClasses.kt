package com.arenaclash.game.data

enum class AttackType { MELEE, RANGED }

enum class SpecialType { SPEED, ATTACK_SPEED, DAMAGE, HP }

data class SpecialBonus(
    val type: SpecialType,
    val perLevel: Float,
    val label: String
)

data class GameClass(
    val id: String,
    val name: String,
    val description: String,
    val color: Int,
    val emoji: String = "",
    val maxHp: Int,
    val speed: Float,
    val damage: Int,
    val attackRange: Float,
    val attackCooldownMs: Int,
    val attackType: AttackType,
    val projectileSpeed: Float = 0f,
    val special: SpecialBonus? = null
)

object ClassRegistry {
    const val ARENA_WIDTH = 1000f
    const val ARENA_HEIGHT = 1500f

    val all: List<GameClass> = listOf(
        GameClass(
            id = "swordsman",
            name = "Мечник",
            description = "Сбалансированный боец ближнего боя. Надёжный выбор для новичка.",
            color = 0xFF4C8DFF.toInt(),
            emoji = "⚔️",
            maxHp = 220,
            speed = 240f,
            damage = 28,
            attackRange = 105f,
            attackCooldownMs = 650,
            attackType = AttackType.MELEE,
            special = SpecialBonus(
                type = SpecialType.SPEED,
                perLevel = 12f,
                label = "скорость передвижения"
            )
        ),
        GameClass(
            id = "archer",
            name = "Лучник",
            description = "Стреляет издалека, но хрупкий. Держи дистанцию.",
            color = 0xFF3FBF6F.toInt(),
            emoji = "🏹",
            maxHp = 150,
            speed = 230f,
            damage = 42,
            attackRange = 520f,
            attackCooldownMs = 900,
            attackType = AttackType.RANGED,
            projectileSpeed = 620f,
            special = SpecialBonus(
                type = SpecialType.ATTACK_SPEED,
                perLevel = 50f,
                label = "мс перезарядки"
            )
        ),
        GameClass(
            id = "assassin",
            name = "Убийца",
            description = "Очень быстрый, бьёт часто и больно, но умирает от пары ударов.",
            color = 0xFFB45CFF.toInt(),
            emoji = "🗡️",
            maxHp = 130,
            speed = 320f,
            damage = 20,
            attackRange = 95f,
            attackCooldownMs = 420,
            attackType = AttackType.MELEE,
            special = SpecialBonus(
                type = SpecialType.DAMAGE,
                perLevel = 3f,
                label = "урон"
            )
        ),
        GameClass(
            id = "mage",
            name = "Маг",
            description = "Медленный, зато его сгустки энергии наносят огромный урон.",
            color = 0xFFFF8A3D.toInt(),
            emoji = "🔮",
            maxHp = 140,
            speed = 190f,
            damage = 68,
            attackRange = 460f,
            attackCooldownMs = 1400,
            attackType = AttackType.RANGED,
            projectileSpeed = 480f,
            special = SpecialBonus(
                type = SpecialType.HP,
                perLevel = 18f,
                label = "запас HP"
            )
        )
    )

    fun byId(id: String): GameClass = all.first { it.id == id }

    fun default(): GameClass = all.first()
}
