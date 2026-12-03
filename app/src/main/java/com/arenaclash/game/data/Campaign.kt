package com.arenaclash.game.data

data class CampaignStage(
    val index: Int,
    val name: String,
    val enemyClassId: String,
    val hpMultiplier: Float,
    val damageMultiplier: Float,
    val speedMultiplier: Float,
    val radiusScale: Float,
    val goldReward: Int,
    val xpReward: Int
) {
    fun toBoss(): Boss = Boss(
        id = "stage_$index",
        name = name,
        description = "",
        baseClassId = enemyClassId,
        color = 0xFF565F7A.toInt(),
        hpMultiplier = hpMultiplier,
        damageMultiplier = damageMultiplier,
        speedMultiplier = speedMultiplier,
        radiusScale = radiusScale,
        reward = goldReward
    )
}

object Campaign {
    const val STAGE_COUNT = 10

    val stages: List<CampaignStage> = listOf(
        CampaignStage(0, "Уровень 1. Первая кровь", "swordsman", 1.0f, 0.9f, 0.9f, 1.0f, 80, 40),
        CampaignStage(1, "Уровень 2. Стрельба из тени", "archer", 1.1f, 1.0f, 1.0f, 1.0f, 100, 50),
        CampaignStage(2, "Уровень 3. Клинок в спину", "assassin", 1.2f, 1.1f, 1.05f, 1.05f, 130, 60),
        CampaignStage(3, "Уровень 4. Искры арканов", "mage", 1.3f, 1.2f, 1.0f, 1.1f, 160, 75),
        CampaignStage(4, "Уровень 5. Опытный мечник", "swordsman", 1.5f, 1.3f, 1.05f, 1.1f, 200, 90),
        CampaignStage(5, "Уровень 6. Снайпер", "archer", 1.7f, 1.4f, 1.1f, 1.15f, 250, 110),
        CampaignStage(6, "Уровень 7. Лезвия бури", "assassin", 1.9f, 1.5f, 1.15f, 1.15f, 300, 130),
        CampaignStage(7, "Уровень 8. Боевой маг", "mage", 2.1f, 1.6f, 1.1f, 1.2f, 350, 150),
        CampaignStage(8, "Уровень 9. Мастер клинка", "swordsman", 2.4f, 1.8f, 1.15f, 1.25f, 420, 175),
        CampaignStage(9, "Уровень 10. Чемпион арены", "swordsman", 2.8f, 2.0f, 1.2f, 1.35f, 500, 200)
    )

    fun byIndex(index: Int): CampaignStage = stages[index]

    fun isUnlocked(index: Int, completedCount: Int): Boolean = index <= completedCount
}
