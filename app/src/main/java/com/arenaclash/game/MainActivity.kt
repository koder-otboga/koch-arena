package com.arenaclash.game

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.arenaclash.game.data.AttackType
import com.arenaclash.game.data.Boss
import com.arenaclash.game.data.BossRegistry
import com.arenaclash.game.data.ClassRegistry
import com.arenaclash.game.data.EquipSlot
import com.arenaclash.game.data.Equipment
import com.arenaclash.game.data.EquipmentStats
import com.arenaclash.game.data.GameClass
import com.arenaclash.game.data.PlayerProfile
import com.arenaclash.game.data.SaveState
import com.arenaclash.game.game.BattleResult
import com.arenaclash.game.game.GameView

class MainActivity : Activity() {

    private lateinit var profile: PlayerProfile
    private var battleView: GameView? = null
    private var currentBossId: String? = null

    private val darkBg = 0xFF14161F.toInt()
    private val cardBg = 0xFF232739.toInt()
    private val accent = 0xFFE5484D.toInt()
    private val goldColor = 0xFFFFD166.toInt()
    private val okColor = 0xFF54D06A.toInt()
    private val dimColor = 0xFFB8BFDA.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        profile = SaveState.load(this)
        showMainMenu()
    }

    override fun onBackPressed() {
        val battle = battleView
        if (battle != null) {
            battle.stop()
            battleView = null
            currentBossId = null
            showMainMenu()
        } else {
            super.onBackPressed()
        }
    }

    private fun setScreen(view: View) {
        setContentView(view)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rootColumn(): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(dp(24), dp(32), dp(24), dp(24))
        layout.setBackgroundColor(darkBg)
        layout.gravity = Gravity.CENTER_HORIZONTAL
        return layout
    }

    private fun title(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 32f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setTextColor(Color.WHITE)
        tv.gravity = Gravity.CENTER
        tv.setPadding(0, dp(12), 0, dp(16))
        return tv
    }

    private fun button(text: String, onClick: () -> Unit): Button {
        val btn = Button(this)
        btn.text = text
        btn.textSize = 18f
        btn.isAllCaps = false
        btn.setTextColor(Color.WHITE)
        btn.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(accent)
        }
        btn.setPadding(0, dp(14), 0, dp(14))
        btn.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(10), 0, dp(10)) }
        btn.setOnClickListener { onClick() }
        return btn
    }

    private fun secondaryButton(text: String, onClick: () -> Unit): Button {
        val btn = button(text, onClick)
        btn.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(cardBg)
        }
        return btn
    }

    private fun card(): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(cardBg)
        }
        card.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(8), 0, dp(8)) }
        return card
    }

    private fun label(text: String, size: Float = 16f, bold: Boolean = false, color: Int = Color.WHITE): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = size
        tv.setTypeface(null, if (bold) Typeface.BOLD else Typeface.NORMAL)
        tv.setTextColor(color)
        return tv
    }

    private fun centered(textView: TextView): TextView {
        textView.gravity = Gravity.CENTER
        return textView
    }

    private fun showMainMenu() {
        currentBossId = null
        val layout = rootColumn()
        layout.addView(title("Koch Batle"))

        layout.addView(centered(label("Золото: ${profile.gold}", 18f, bold = true, color = goldColor)))

        val gameClass = profile.selectedClass()
        val stats = Equipment.statsFor(profile, gameClass)
        layout.addView(centered(label("Класс: ${gameClass.name}")))
        layout.addView(centered(label("Бонусы: +${stats.damageBonus} урона, +${stats.hpBonus} HP", color = dimColor)))

        layout.addView(button("В бой!") { startBattle() })
        layout.addView(secondaryButton("Боссы") { showBosses() })
        layout.addView(secondaryButton("Выбор класса") { showClassSelect() })
        layout.addView(secondaryButton("Кузница (улучшения)") { showShop() })

        setScreen(layout)
    }

    private fun showClassSelect() {
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(darkBg)
        val layout = rootColumn()
        layout.addView(title("Выбор класса"))

        for (gameClass in ClassRegistry.all) {
            val card = card()

            val nameRow = LinearLayout(this)
            nameRow.orientation = LinearLayout.HORIZONTAL
            nameRow.gravity = Gravity.CENTER_VERTICAL

            val dot = View(this)
            dot.layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                setMargins(0, 0, dp(10), 0)
            }
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(gameClass.color)
            }
            nameRow.addView(dot)
            nameRow.addView(label(gameClass.name, 20f, bold = true))

            card.addView(nameRow)
            card.addView(label(gameClass.description, 14f, color = dimColor))
            card.addView(label("HP: ${gameClass.maxHp}  •  Урон: ${gameClass.damage}  •  Скорость: ${gameClass.speed.toInt()}", 14f))
            card.addView(label("Атака: ${if (gameClass.attackType == AttackType.MELEE) "ближний бой" else "дальний бой"}", 14f))
            val special = gameClass.special
            if (special != null) {
                card.addView(label("Аксессуар: ${special.label}", 14f, color = goldColor))
            }

            val isSelected = profile.selectedClassId == gameClass.id
            card.addView(
                if (isSelected) label("Выбран", 15f, bold = true, color = okColor).apply {
                    setPadding(0, dp(8), 0, 0)
                }
                else secondaryButton("Выбрать") {
                    profile.selectedClassId = gameClass.id
                    SaveState.save(this, profile)
                    showClassSelect()
                }
            )

            layout.addView(card)
        }

        layout.addView(secondaryButton("Назад") { showMainMenu() })
        scroll.addView(layout)
        setScreen(scroll)
    }

    private fun showShop() {
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(darkBg)
        val layout = rootColumn()
        layout.addView(title("Кузница"))

        val gameClass = profile.selectedClass()
        layout.addView(centered(label("Золото: ${profile.gold}", 18f, bold = true, color = goldColor)))
        layout.addView(centered(label("Улучшения для класса «${gameClass.name}»", color = dimColor)))

        for (slot in EquipSlot.values()) {
            val level = profile.upgradeLevel(gameClass.id, slot)
            val cost = Equipment.upgradeCost(level)

            val card = card()
            card.addView(label(slot.title, 20f, bold = true))
            card.addView(label("Уровень: $level / ${Equipment.MAX_LEVEL}", 15f))
            card.addView(label("Текущий бонус: ${Equipment.bonusText(gameClass, slot, level)}", 15f))

            if (level >= Equipment.MAX_LEVEL) {
                card.addView(label("Максимальный уровень!", 15f, bold = true, color = okColor).apply {
                    setPadding(0, dp(8), 0, 0)
                })
            } else {
                card.addView(label(
                    "Следующий уровень: ${Equipment.bonusText(gameClass, slot, level + 1)}",
                    15f,
                    color = dimColor
                ))
                card.addView(
                    button("Улучшить — $cost зол.") {
                        if (profile.buyUpgrade(gameClass.id, slot)) {
                            SaveState.save(this, profile)
                            showShop()
                        } else {
                            Toast.makeText(this, "Не хватает золота", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            layout.addView(card)
        }

        layout.addView(secondaryButton("Назад") { showMainMenu() })
        scroll.addView(layout)
        setScreen(scroll)
    }

    private fun showBosses() {
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(darkBg)
        val layout = rootColumn()
        layout.addView(title("Боссы"))

        layout.addView(centered(label("Золото: ${profile.gold}", 18f, bold = true, color = goldColor)))
        layout.addView(centered(label("Боссы опаснее обычных соперников, зато платят намного больше", 14f, color = dimColor)))

        for (boss in BossRegistry.all) {
            layout.addView(bossCard(boss))
        }

        layout.addView(secondaryButton("Назад") { showMainMenu() })
        scroll.addView(layout)
        setScreen(scroll)
    }

    private fun bossCard(boss: Boss): LinearLayout {
        val card = card()

        val nameRow = LinearLayout(this)
        nameRow.orientation = LinearLayout.HORIZONTAL
        nameRow.gravity = Gravity.CENTER_VERTICAL

        val dot = View(this)
        dot.layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
            setMargins(0, 0, dp(10), 0)
        }
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(boss.color)
        }
        nameRow.addView(dot)
        nameRow.addView(label(boss.name, 20f, bold = true))

        if (profile.hasDefeatedBoss(boss.id)) {
            nameRow.addView(label("  Побеждён ✓", 14f, bold = true, color = okColor))
        }

        card.addView(nameRow)
        card.addView(label(boss.description, 14f, color = dimColor))

        val base = ClassRegistry.byId(boss.baseClassId)
        card.addView(label("Класс: ${base.name}", 14f))
        card.addView(label(
            "HP: ×${boss.hpMultiplier}  •  Урон: ×${boss.damageMultiplier}  •  Скорость: ×${boss.speedMultiplier}",
            14f
        ))
        card.addView(label("Награда за победу: ${boss.reward} зол.", 15f, bold = true, color = goldColor))

        card.addView(
            button("Вызвать на бой") { startBattle(boss.id) }
        )
        return card
    }

    private fun startBattle(bossId: String? = null) {
        val playerClass: GameClass = profile.selectedClass()
        val playerStats: EquipmentStats = Equipment.statsFor(profile, playerClass)
        currentBossId = bossId

        val boss = bossId?.let { BossRegistry.byId(it) }
        val enemyClass = if (boss != null) {
            ClassRegistry.byId(boss.baseClassId)
        } else {
            ClassRegistry.all.filter { it.id != playerClass.id }.random()
        }

        val view = GameView(
            context = this,
            playerClassId = playerClass.id,
            playerStats = playerStats,
            enemyClassId = enemyClass.id,
            boss = boss
        ) { result -> onBattleFinished(result) }

        battleView = view
        setScreen(view)
        view.start()
    }

    private fun onBattleFinished(result: BattleResult) {
        battleView = null

        val boss = currentBossId?.let { BossRegistry.byId(it) }
        currentBossId = null

        val reward = when {
            boss != null && result == BattleResult.WIN -> boss.reward
            boss != null && result == BattleResult.DRAW -> Equipment.REWARD_FOR_DRAW
            boss != null -> Equipment.REWARD_FOR_BOSS_LOSS
            result == BattleResult.WIN -> Equipment.rewardForWin(winStreak = 0)
            result == BattleResult.DRAW -> Equipment.REWARD_FOR_DRAW
            else -> Equipment.REWARD_FOR_LOSS
        }

        if (boss != null && result == BattleResult.WIN) {
            profile.defeatBoss(boss.id)
        }

        profile.addGold(reward)
        SaveState.save(this, profile)
        Toast.makeText(this, "Награда: $reward зол.", Toast.LENGTH_LONG).show()
        showMainMenu()
    }
}
