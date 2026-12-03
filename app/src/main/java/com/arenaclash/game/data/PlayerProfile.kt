package com.arenaclash.game.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PlayerProfile private constructor(
    var gold: Int,
    var selectedClassId: String,
    var xp: Int,
    var campaignCompleted: Int,
    private val upgrades: MutableMap<String, Int>,
    val defeatedBosses: MutableSet<String>
) {
    val levelProgress: LevelProgress
        get() = LevelProgress(xp)

    fun addXp(amount: Int) {
        xp = (xp + amount).coerceAtLeast(0)
    }
    fun upgradeKey(classId: String, slot: EquipSlot): String = "$classId:${slot.name}"

    fun upgradeLevel(classId: String, slot: EquipSlot): Int = upgrades[upgradeKey(classId, slot)] ?: 0

    fun setUpgradeLevel(classId: String, slot: EquipSlot, level: Int) {
        upgrades[upgradeKey(classId, slot)] = level.coerceIn(0, Equipment.MAX_LEVEL)
    }

    fun canUpgrade(classId: String, slot: EquipSlot): Boolean {
        val level = upgradeLevel(classId, slot)
        return level < Equipment.MAX_LEVEL && gold >= Equipment.upgradeCost(level)
    }

    fun buyUpgrade(classId: String, slot: EquipSlot): Boolean {
        if (!canUpgrade(classId, slot)) return false
        val level = upgradeLevel(classId, slot)
        gold -= Equipment.upgradeCost(level)
        setUpgradeLevel(classId, slot, level + 1)
        return true
    }

    fun addGold(amount: Int) {
        gold = (gold + amount).coerceAtLeast(0)
    }

    fun campaignStageUnlocked(index: Int): Boolean = Campaign.isUnlocked(index, campaignCompleted)

    fun completeCampaignStage(index: Int) {
        if (index == campaignCompleted) campaignCompleted++
    }

    fun hasDefeatedBoss(bossId: String): Boolean = bossId in defeatedBosses

    fun defeatBoss(bossId: String) {
        defeatedBosses.add(bossId)
    }

    fun selectedClass(): GameClass = ClassRegistry.byId(selectedClassId)

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("gold", gold)
        obj.put("selectedClassId", selectedClassId)
        val up = JSONObject()
        for ((key, value) in upgrades) up.put(key, value)
        obj.put("upgrades", up)
        val bosses = JSONArray()
        for (bossId in defeatedBosses) bosses.put(bossId)
        obj.put("defeatedBosses", bosses)
        obj.put("xp", xp)
        obj.put("campaignCompleted", campaignCompleted)
        return obj.toString()
    }

    companion object {
        fun fromJson(text: String): PlayerProfile {
            val obj = JSONObject(text)
            val upgrades = LinkedHashMap<String, Int>()
            val up = obj.optJSONObject("upgrades") ?: JSONObject()
            for (key in up.keys()) upgrades[key] = up.optInt(key, 0)
            val bosses = LinkedHashSet<String>()
            val bossesArray = obj.optJSONArray("defeatedBosses") ?: JSONArray()
            for (i in 0 until bossesArray.length()) bosses.add(bossesArray.optString(i))
            return PlayerProfile(
                gold = obj.optInt("gold", 0),
                selectedClassId = obj.optString("selectedClassId", ClassRegistry.default().id),
                xp = obj.optInt("xp", 0),
                campaignCompleted = obj.optInt("campaignCompleted", 0),
                upgrades = upgrades,
                defeatedBosses = bosses
            )
        }

        fun fresh(): PlayerProfile = PlayerProfile(
            gold = 150,
            selectedClassId = ClassRegistry.default().id,
            xp = 0,
            campaignCompleted = 0,
            upgrades = LinkedHashMap(),
            defeatedBosses = LinkedHashSet()
        )
    }
}

object SaveState {
    private const val PREFS_NAME = "arena_clash_save"
    private const val KEY_PROFILE = "profile"

    fun load(context: Context): PlayerProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val text = prefs.getString(KEY_PROFILE, null) ?: return PlayerProfile.fresh()
        return runCatching { PlayerProfile.fromJson(text) }.getOrDefault(PlayerProfile.fresh())
    }

    fun save(context: Context, profile: PlayerProfile) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PROFILE, profile.toJson()).apply()
    }
}
