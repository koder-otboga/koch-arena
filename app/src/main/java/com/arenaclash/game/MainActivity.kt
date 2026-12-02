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

    private val darkBg = 0xFF14161F.toInt()
    private val cardBg = 0xFF232739.toInt()
    private val accent = 0xFFE5484D.toInt()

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

    private fun showMainMenu() {
        val layout = rootColumn()
        layout.addView(title("Арена Классов"))

        val gold = label("Золото: ${profile.gold}", 18f, bold = true, color = 0xFFFFD166.toInt())
        gold.gravity = Gravity.CENTER
        layout.addView(gold)

        layout.addView(label("Выбранный класс: ${profile.selectedClass().name}").apply {
            gravity = Gravity.CENTER
        })

        val stats = Equipment.statsFor(profile, profile.selectedClassId)
        layout.addView(label("Бонусы: +${stats.damageBonus} урона, +${stats.hpBonus} HP").apply {
            gravity = Gravity.CENTER
        })

        layout.addView(button("В бой!", ::startBattle))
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
            card.orientation = LinearLayout.VERTICAL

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
            card.addView(label(gameClass.description, 14f, color = 0xFFB8BFDA.toInt()))
            card.addView(label("HP: ${gameClass.maxHp}  •  Урон: ${gameClass.damage}  •  Скорость: ${gameClass.speed.toInt()}", 14f))
            card.addView(label("Атака: ${if (gameClass.attackType == com.arenaclash.game.data.AttackType.MELEE) "ближний бой" else "дальний бой"}", 14f))

            val isSelected = profile.selectedClassId == gameClass.id
            card.addView(
                if (isSelected) label("Выбран", 15f, bold = true, color = 0xFF54D06A.toInt()).apply {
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

        val gold = label("Золото: ${profile.gold}", 18f, bold = true, color = 0xFFFFD166.toInt())
        gold.gravity = Gravity.CENTER
        layout.addView(gold)

        layout.addView(label("Улучшения для класса «${profile.selectedClass().name}»").apply {
            gravity = Gravity.CENTER
        })

        for (slot in EquipSlot.values()) {
            val level = profile.upgradeLevel(profile.selectedClassId, slot)
            val cost = Equipment.upgradeCost(level)
            val bonus = Equipment.bonusFor(slot, level)
            val nextBonus = Equipment.bonusFor(slot, level + 1)

            val card = card()
            card.addView(label(slot.title, 20f, bold = true))
            card.addView(label("Уровень: $level / ${Equipment.MAX_LEVEL}", 15f))
            card.addView(label("Текущий бонус: +$bonus", 15f))

            if (level >= Equipment.MAX_LEVEL) {
                card.addView(label("Максимальный уровень!", 15f, bold = true, color = 0xFF54D06A.toInt()).apply {
                    setPadding(0, dp(8), 0, 0)
                })
            } else {
                card.addView(label("Следующий уровень: +$nextBonus", 15f, color = 0xFFB8BFDA.toInt()))
                card.addView(
                    button("Улучшить — $cost зол.") {
                        if (profile.buyUpgrade(profile.selectedClassId, slot)) {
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

    private fun startBattle() {
        val playerClass: GameClass = profile.selectedClass()
        val playerStats: EquipmentStats = Equipment.statsFor(profile, playerClass.id)

        val enemyClass = ClassRegistry.all.filter { it.id != playerClass.id }.random()

        val view = GameView(
            context = this,
            playerClassId = playerClass.id,
            playerStats = playerStats,
            enemyClassId = enemyClass.id
        ) { result -> onBattleFinished(result) }

        battleView = view
        setScreen(view)
        view.start()
    }

    private fun onBattleFinished(result: BattleResult) {
        battleView = null
        val reward = when (result) {
            BattleResult.WIN -> Equipment.rewardForWin(winStreak = 0)
            BattleResult.LOSE -> Equipment.REWARD_FOR_LOSS
            BattleResult.DRAW -> Equipment.REWARD_FOR_DRAW
        }
        profile.addGold(reward)
        SaveState.save(this, profile)
        Toast.makeText(this, "Награда: $reward зол.", Toast.LENGTH_LONG).show()
        showMainMenu()
    }
}
