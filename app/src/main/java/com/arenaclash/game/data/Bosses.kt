package com.arenaclash.game.data

data class Boss(
    val id: String,
    val name: String,
    val description: String,
    val baseClassId: String,
    val color: Int,
    val emoji: String = "",
    val hpMultiplier: Float,
    val damageMultiplier: Float,
    val speedMultiplier: Float,
    val radiusScale: Float,
    val reward: Int
)

object BossRegistry {
    val all: List<Boss> = listOf(
        Boss(
            id = "titan",
            name = "Рыцарь-Титан",
            description = "Гора мышц в тяжёлой броне. Медленный, но каждый его удар — приговор.",
            baseClassId = "swordsman",
            color = 0xFFC9A227.toInt(),
            emoji = "🛡️",
            hpMultiplier = 3.5f,
            damageMultiplier = 1.5f,
            speedMultiplier = 0.9f,
            radiusScale = 1.6f,
            reward = 400
        ),
        Boss(
            id = "shadow",
            name = "Тень",
            description = "Убийца из легенды: мелькает по арене и разрывает жертву в клочья.",
            baseClassId = "assassin",
            color = 0xFF7048B6.toInt(),
            emoji = "👤",
            hpMultiplier = 2.2f,
            damageMultiplier = 1.8f,
            speedMultiplier = 1.25f,
            radiusScale = 1.2f,
            reward = 500
        ),
        Boss(
            id = "king",
            name = "Король Лучников",
            description = "Ни одна стрела этого короля не летела мимо. Не подпускайте — и не подходите.",
            baseClassId = "archer",
            color = 0xFF2E8B57.toInt(),
            emoji = "🎯",
            hpMultiplier = 3f,
            damageMultiplier = 1.7f,
            speedMultiplier = 1f,
            radiusScale = 1.4f,
            reward = 600
        ),
        Boss(
            id = "archmage",
            name = "Архимаг",
            description = "Повелитель арканной энергии. Его сгустки прожигают даже камень.",
            baseClassId = "mage",
            color = 0xFFB22222.toInt(),
            emoji = "✨",
            hpMultiplier = 3.2f,
            damageMultiplier = 2f,
            speedMultiplier = 0.95f,
            radiusScale = 1.5f,
            reward = 700
        )
    )

    fun byId(id: String): Boss = all.first { it.id == id }
}
