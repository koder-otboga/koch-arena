package com.arenaclash.game.data

import kotlin.math.roundToInt

enum class EquipSlot(val title: String) {
    WEAPON("Оружие"),
    ARMOR("Броня")
}

data class EquipmentStats(
    val damageBonus: Int = 0,
    val hpBonus: Int = 0
)

object Equipment {
    const val MAX_LEVEL = 5

    fun upgradeCost(currentLevel: Int): Int = 100 + currentLevel * 150

    fun bonusFor(slot: EquipSlot, level: Int): Int = when (slot) {
        EquipSlot.WEAPON -> 3 * level
        EquipSlot.ARMOR -> 20 * level
    }

    fun statsFor(profile: PlayerProfile, classId: String): EquipmentStats {
        val weaponLevel = profile.upgradeLevel(classId, EquipSlot.WEAPON)
        val armorLevel = profile.upgradeLevel(classId, EquipSlot.ARMOR)
        return EquipmentStats(
            damageBonus = bonusFor(EquipSlot.WEAPON, weaponLevel),
            hpBonus = bonusFor(EquipSlot.ARMOR, armorLevel)
        )
    }

    fun rewardForWin(winStreak: Int): Int = 100 + 10 * winStreak.coerceAtMost(5)

    const val REWARD_FOR_LOSS = 30
    const val REWARD_FOR_DRAW = 60

    fun formatCost(cost: Int): String = "${cost.roundToInt()} зол."
}
