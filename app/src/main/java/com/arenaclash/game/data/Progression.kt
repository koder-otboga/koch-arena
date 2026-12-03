package com.arenaclash.game.data

object Progression {
    const val HP_BONUS_PER_LEVEL = 4
    const val DAMAGE_BONUS_PER_LEVEL = 1

    fun xpToNextLevel(level: Int): Int = 100 + (level - 1) * 50

    fun hpBonus(level: Int): Int = HP_BONUS_PER_LEVEL * (level - 1)

    fun damageBonus(level: Int): Int = DAMAGE_BONUS_PER_LEVEL * (level - 1)
}

class LevelProgress(private val xpTotal: Int) {
    val xp: Int = xpTotal

    val level: Int
        get() {
            var lvl = 1
            var remaining = xp
            while (remaining >= Progression.xpToNextLevel(lvl)) {
                remaining -= Progression.xpToNextLevel(lvl)
                lvl++
            }
            return lvl
        }

    val xpIntoCurrentLevel: Int
        get() {
            var lvl = 1
            var remaining = xp
            while (remaining >= Progression.xpToNextLevel(lvl)) {
                remaining -= Progression.xpToNextLevel(lvl)
                lvl++
            }
            return remaining
        }

    val xpForNextLevel: Int
        get() = Progression.xpToNextLevel(level)

    fun progressText(): String = "Уровень $level • XP $xpIntoCurrentLevel/${xpForNextLevel}"
}
