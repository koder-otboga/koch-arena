package com.arenaclash.game.data

enum class EquipSlot(val title: String) {
    WEAPON("Оружие"),
    ARMOR("Броня"),
    ACCESSORY("Аксессуар")
}

data class EquipmentStats(
    val damageBonus: Int = 0,
    val hpBonus: Int = 0,
    val speedBonus: Float = 0f,
    val cooldownReductionMs: Int = 0
)

object Equipment {
    const val MAX_LEVEL = 5

    fun upgradeCost(currentLevel: Int): Int = 100 + currentLevel * 150

    fun bonusFor(slot: EquipSlot, level: Int): Int = when (slot) {
        EquipSlot.WEAPON -> 3 * level
        EquipSlot.ARMOR -> 20 * level
        EquipSlot.ACCESSORY -> 0
    }

    fun statsFor(profile: PlayerProfile, gameClass: GameClass): EquipmentStats {
        val weaponLevel = profile.upgradeLevel(gameClass.id, EquipSlot.WEAPON)
        val armorLevel = profile.upgradeLevel(gameClass.id, EquipSlot.ARMOR)
        val accessoryLevel = profile.upgradeLevel(gameClass.id, EquipSlot.ACCESSORY)

        var damageBonus = bonusFor(EquipSlot.WEAPON, weaponLevel)
        var hpBonus = bonusFor(EquipSlot.ARMOR, armorLevel)
        var speedBonus = 0f
        var cooldownReductionMs = 0

        val special = gameClass.special
        if (special != null && accessoryLevel > 0) {
            when (special.type) {
                SpecialType.DAMAGE -> damageBonus += (special.perLevel * accessoryLevel).toInt()
                SpecialType.HP -> hpBonus += (special.perLevel * accessoryLevel).toInt()
                SpecialType.SPEED -> speedBonus += special.perLevel * accessoryLevel
                SpecialType.ATTACK_SPEED -> cooldownReductionMs += (special.perLevel * accessoryLevel).toInt()
            }
        }

        return EquipmentStats(damageBonus, hpBonus, speedBonus, cooldownReductionMs)
    }

    fun bonusText(gameClass: GameClass, slot: EquipSlot, level: Int): String {
        if (slot != EquipSlot.ACCESSORY) {
            val bonus = bonusFor(slot, level)
            return if (slot == EquipSlot.WEAPON) "+$bonus к урону" else "+$bonus к HP"
        }
        val special = gameClass.special ?: return "нет эффекта"
        val value = (special.perLevel * level).toInt()
        return when (special.type) {
            SpecialType.DAMAGE -> "+$value к урону"
            SpecialType.HP -> "+$value к HP"
            SpecialType.SPEED -> "+$value к скорости"
            SpecialType.ATTACK_SPEED -> "−$value мс перезарядки"
        }
    }

    fun rewardForWin(winStreak: Int): Int = 100 + 10 * winStreak.coerceAtMost(5)

    const val REWARD_FOR_LOSS = 30
    const val REWARD_FOR_DRAW = 60
    const val REWARD_FOR_BOSS_LOSS = 50
}
