package com.arenaclash.game

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.arenaclash.game.data.Appearance
import com.arenaclash.game.data.AttackType
import com.arenaclash.game.data.Boss
import com.arenaclash.game.data.BossRegistry
import com.arenaclash.game.data.Campaign
import com.arenaclash.game.data.CampaignStage
import com.arenaclash.game.data.ClassRegistry
import com.arenaclash.game.data.EquipSlot
import com.arenaclash.game.data.Equipment
import com.arenaclash.game.data.EquipmentStats
import com.arenaclash.game.data.GameClass
import com.arenaclash.game.data.PlayerProfile
import com.arenaclash.game.data.Progression
import com.arenaclash.game.data.SaveState
import com.arenaclash.game.game.BattleResult
import com.arenaclash.game.game.GameView

class MainActivity : Activity() {

    private lateinit var profile: PlayerProfile
    private var battleView: GameView? = null
    private var currentBossId: String? = null
    private var currentStageIndex: Int? = null

    // ==== Палитра ====
    private val bgTop = 0xFF1E2336.toInt()
    private val bgBottom = 0xFF101219.toInt()
    private val cardBg = 0xFF232945.toInt()
    private val cardBgLight = 0xFF2B3252.toInt()
    private val cardStroke = 0xFF3A4266.toInt()
    private val accent = 0xFFE5484D.toInt()
    private val accentLight = 0xFFF26B6F.toInt()
    private val accentDark = 0xFFC93A40.toInt()
    private val goldColor = 0xFFFFC94D.toInt()
    private val okColor = 0xFF58D878.toInt()
    private val xpColor = 0xFF4DA3FF.toInt()
    private val dimColor = 0xFF9AA3C7.toInt()
    private val lockColor = 0xFF737B99.toInt()
    private val white = Color.WHITE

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
            currentStageIndex = null
            showMainMenu()
        } else {
            super.onBackPressed()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_PHOTO && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            savePhoto(uri)
        }
    }

    private fun savePhoto(uri: Uri) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            } ?: throw IllegalStateException("Пустой поток")

            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 512 || bounds.outHeight / (sample * 2) >= 512) {
                sample *= 2
            }

            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: throw IllegalStateException("Не удалось открыть изображение")

            Appearance.photoFile(this).outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bitmap.recycle()
        }.onSuccess {
            Toast.makeText(this, "Фото героя обновлено", Toast.LENGTH_SHORT).show()
            showAppearance()
        }.onFailure {
            Toast.makeText(this, "Не удалось загрузить фото", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setScreen(view: View) {
        setContentView(view)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // ==== Фон и каркас экрана ====

    private fun gradientBackground(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(bgTop, bgBottom)
    )

    private fun rootColumn(): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(dp(18), dp(24), dp(18), dp(24))
        layout.background = gradientBackground()
        layout.gravity = Gravity.CENTER_HORIZONTAL
        return layout
    }

    private fun scrollScreen(): Pair<ScrollView, LinearLayout> {
        val scroll = ScrollView(this)
        scroll.background = gradientBackground()
        scroll.isVerticalScrollBarEnabled = false
        val layout = rootColumn()
        scroll.addView(layout)
        return scroll to layout
    }

    // ==== Базовые элементы ====

    private fun title(text: String, size: Float = 30f): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = size
        tv.setTypeface(null, Typeface.BOLD)
        tv.letterSpacing = 0.04f
        tv.setTextColor(white)
        tv.gravity = Gravity.CENTER
        tv.setShadowLayer(14f, 0f, 5f, 0x66000000)
        tv.setPadding(0, dp(10), 0, dp(14))
        return tv
    }

    private fun subtitle(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 14f
        tv.setTextColor(dimColor)
        tv.gravity = Gravity.CENTER
        tv.setPadding(dp(8), 0, dp(8), dp(6))
        return tv
    }

    private fun ripple(content: GradientDrawable): RippleDrawable {
        val mask = GradientDrawable().apply {
            cornerRadius = content.cornerRadius
            shape = content.shape
            setColor(0xFFFFFFFF.toInt())
        }
        return RippleDrawable(ColorStateList.valueOf(0x30FFFFFF), content, mask)
    }

    private fun accentButtonBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(accentLight, accentDark)
    ).apply { cornerRadius = dp(16).toFloat() }

    private fun secondaryButtonBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(cardBgLight, cardBg)
    ).apply {
        cornerRadius = dp(16).toFloat()
        setStroke(dp(1), cardStroke)
    }

    private fun button(text: String, onClick: () -> Unit): Button {
        val btn = Button(this)
        btn.text = text
        btn.textSize = 17f
        btn.isAllCaps = false
        btn.setTypeface(null, Typeface.BOLD)
        btn.setTextColor(white)
        btn.stateListAnimator = null
        btn.background = ripple(accentButtonBg())
        btn.setPadding(dp(12), dp(6), dp(12), dp(6))
        btn.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(4), dp(8), dp(4), dp(8)) }
        btn.setOnClickListener { onClick() }
        return btn
    }

    private fun secondaryButton(text: String, onClick: () -> Unit): Button {
        val btn = button(text, onClick)
        btn.background = ripple(secondaryButtonBg())
        return btn
    }

    private fun bigPlayButton(text: String, onClick: () -> Unit): Button {
        val btn = button(text, onClick)
        btn.textSize = 21f
        btn.setPadding(dp(12), dp(10), dp(12), dp(10))
        btn.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(4), dp(14), dp(4), dp(6)) }
        return btn
    }

    private fun card(vararg children: View, tint: Int? = null): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(tint ?: cardBg)
            setStroke(dp(1), cardStroke)
        }
        card.elevation = dp(3).toFloat()
        for (child in children) {
            card.addView(child)
        }
        card.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(4), dp(8), dp(4), dp(8)) }
        return card
    }

    private fun label(text: String, size: Float = 16f, bold: Boolean = false, color: Int = white): TextView {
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

    private fun chip(text: String, bgColor: Int, textColor: Int): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 13f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setTextColor(textColor)
        tv.gravity = Gravity.CENTER
        tv.background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(bgColor)
        }
        tv.setPadding(dp(12), dp(5), dp(12), dp(5))
        return tv
    }

    private fun statRow(label: String, value: String, valueColor: Int = white): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(0, dp(3), 0, dp(3))

        val left = label(label, 14f, color = dimColor)
        left.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(left)

        val right = label(value, 14f, bold = true, color = valueColor)
        right.gravity = Gravity.END
        right.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        row.addView(right)
        return row
    }

    private fun rowOf(vararg views: View): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        for (v in views) {
            row.addView(
                v,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { setMargins(dp(4), 0, dp(4), 0) }
            )
        }
        return row
    }

    private fun xpBar(fraction: Float, color: Int = xpColor): View {
        val h = dp(12)
        val frame = FrameLayout(this)
        frame.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            h
        ).apply { setMargins(dp(6), dp(6), dp(6), dp(4)) }

        val bg = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(0xFF151930.toInt())
        }
        val fill = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(color)
        }
        val clip = ClipDrawable(fill, Gravity.LEFT, ClipDrawable.HORIZONTAL)
        val layer = LayerDrawable(arrayOf(bg, clip))
        layer.setId(0, android.R.id.background)
        layer.setId(1, android.R.id.progress)

        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        pb.max = 10000
        pb.progress = (fraction.coerceIn(0f, 1f) * 10000).toInt()
        pb.progressDrawable = layer
        pb.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        frame.addView(pb)
        return frame
    }

    private fun avatarDot(emoji: String, color: Int, sizeDp: Int, emojiSize: Float): TextView {
        val tv = TextView(this)
        tv.text = emoji
        tv.textSize = emojiSize
        tv.gravity = Gravity.CENTER
        tv.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(dp(2), 0x33FFFFFF)
        }
        tv.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
            setMargins(0, 0, dp(12), 0)
        }
        return tv
    }

    private fun heroAvatar(sizeDp: Int): View {
        val gameClass = profile.selectedClass()
        val frame = FrameLayout(this)
        val s = dp(sizeDp)
        frame.layoutParams = LinearLayout.LayoutParams(s, s).apply {
            gravity = Gravity.CENTER
            setMargins(0, dp(4), 0, dp(10))
        }

        if (Appearance.hasPhoto(this)) {
            val iv = ImageView(this)
            val bitmap = BitmapFactory.decodeFile(Appearance.photoFile(this).absolutePath)
            iv.setImageBitmap(bitmap)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.clipToOutline = true
            iv.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            frame.addView(iv, FrameLayout.LayoutParams(s, s))

            val ring = View(this)
            ring.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(dp(3), goldColor)
            }
            frame.addView(ring, FrameLayout.LayoutParams(s, s))
        } else {
            val dot = avatarDot(gameClass.emoji, gameClass.color, sizeDp, sizeDp * 0.42f)
            dot.layoutParams = FrameLayout.LayoutParams(s, s)
            frame.addView(dot)
        }
        return frame
    }

    private fun goldHeader(): LinearLayout {
        val header = card()
        header.setPadding(dp(16), dp(12), dp(16), dp(12))

        val gold = label("💰 ${profile.gold}", 20f, bold = true, color = goldColor)
        gold.gravity = Gravity.CENTER
        gold.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

        val level = profile.levelProgress
        val levelText = label("🏅 Ур. ${level.level}", 20f, bold = true, color = xpColor)
        levelText.gravity = Gravity.CENTER
        levelText.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

        header.addView(rowOf(gold, levelText))
        header.addView(xpBar(level.xpIntoCurrentLevel.toFloat() / level.xpForNextLevel.coerceAtLeast(1)))
        header.addView(
            centered(label(level.progressText(), 12f, color = dimColor)).apply {
                setPadding(0, 0, 0, dp(2))
            }
        )
        return header
    }

    // ==== Экраны ====

    private fun showMainMenu() {
        currentBossId = null
        currentStageIndex = null
        val (scroll, layout) = scrollScreen()

        layout.addView(title("Koch Batlle", 34f))
        layout.addView(subtitle("Арена · Боссы · Кампания"))

        val gameClass = profile.selectedClass()
        val stats = playerStats(gameClass)

        val heroCard = card()
        heroCard.gravity = Gravity.CENTER_HORIZONTAL
        heroCard.addView(heroAvatar(84))
        heroCard.addView(
            centered(label("${gameClass.emoji} ${gameClass.name}", 22f, bold = true)).apply {
                setPadding(0, dp(4), 0, dp(6))
            }
        )
        heroCard.addView(
            centered(label("Урон: ${gameClass.damage + stats.damageBonus}   •   HP: ${gameClass.maxHp + stats.hpBonus}", 14f, color = dimColor))
        )
        layout.addView(heroCard)

        layout.addView(goldHeader())

        layout.addView(bigPlayButton("⚔️ В БОЙ!") { startBattle() })

        val pad = View(this)
        pad.minimumHeight = dp(4)
        layout.addView(pad)

        layout.addView(rowOf(
            navButton("🗺 Уровни\n(кампания)") { showCampaign() },
            navButton("👹 Боссы") { showBosses() }
        ))
        layout.addView(rowOf(
            navButton("🧬 Сменить\nкласс") { showClassSelect() },
            navButton("🛠 Улучшить\nснаряжение") { showShop() }
        ))
        layout.addView(navButton("🎭 Кастомизация героя") { showAppearance() })

        setScreen(scroll)
    }

    private fun navButton(text: String, onClick: () -> Unit): Button {
        val btn = button(text, onClick)
        btn.textSize = 16f
        btn.background = ripple(secondaryButtonBg())
        return btn
    }

    private fun playerStats(gameClass: GameClass): EquipmentStats {
        val base = Equipment.statsFor(profile, gameClass)
        val level = profile.levelProgress.level
        return EquipmentStats(
            damageBonus = base.damageBonus + Progression.damageBonus(level),
            hpBonus = base.hpBonus + Progression.hpBonus(level),
            speedBonus = base.speedBonus,
            cooldownReductionMs = base.cooldownReductionMs
        )
    }

    private fun showClassSelect() {
        val (scroll, layout) = scrollScreen()
        layout.addView(title("Выбор класса"))
        layout.addView(subtitle("Каждый класс играет по-своему"))

        for (gameClass in ClassRegistry.all) {
            val isSelected = profile.selectedClassId == gameClass.id
            val card = card(tint = if (isSelected) 0xFF28324F.toInt() else null)

            val nameRow = LinearLayout(this)
            nameRow.orientation = LinearLayout.HORIZONTAL
            nameRow.gravity = Gravity.CENTER_VERTICAL
            nameRow.addView(avatarDot(gameClass.emoji, gameClass.color, 54, 24f))
            nameRow.addView(label(gameClass.name, 20f, bold = true))
            if (isSelected) {
                val badge = chip("✓ Выбран", 0x2658D878, okColor)
                badge.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(dp(10), 0, 0, 0) }
                nameRow.addView(badge)
            }
            card.addView(nameRow)

            card.addView(
                label(gameClass.description, 14f, color = dimColor).apply {
                    setPadding(0, dp(8), 0, dp(4))
                }
            )

            card.addView(statRow("❤️ Здоровье", "${gameClass.maxHp}"))
            card.addView(statRow("🗡 Урон", "${gameClass.damage}"))
            card.addView(statRow("👟 Скорость", "${gameClass.speed.toInt()}"))
            card.addView(
                statRow(
                    "🎯 Атака",
                    if (gameClass.attackType == AttackType.MELEE) "ближний бой" else "дальний бой"
                )
            )

            val special = gameClass.special
            if (special != null) {
                val specialChip = chip("Аксессуар: ${special.label}", 0x26FFC94D, goldColor)
                specialChip.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(8), 0, 0) }
                card.addView(specialChip)
            }

            if (isSelected) {
                card.addView(
                    label("Этот класс уже в бою", 15f, bold = true, color = okColor).apply {
                        gravity = Gravity.CENTER
                        setPadding(0, dp(10), 0, dp(2))
                    }
                )
            } else {
                card.addView(
                    secondaryButton("Выбрать") {
                        profile.selectedClassId = gameClass.id
                        SaveState.save(this, profile)
                        showClassSelect()
                    }
                )
            }

            layout.addView(card)
        }

        layout.addView(secondaryButton("← Назад") { showMainMenu() })
        setScreen(scroll)
    }

    private fun showShop() {
        val (scroll, layout) = scrollScreen()
        layout.addView(title("🛠 Кузница"))
        layout.addView(
            centered(label("💰 ${profile.gold}", 20f, bold = true, color = goldColor)).apply {
                setPadding(0, dp(2), 0, dp(2))
            }
        )

        val gameClass = profile.selectedClass()
        layout.addView(subtitle("Улучшения для класса «${gameClass.name}»"))

        for (slot in EquipSlot.values()) {
            val level = profile.upgradeLevel(gameClass.id, slot)
            val cost = Equipment.upgradeCost(level)

            val card = card()
            val headRow = LinearLayout(this)
            headRow.orientation = LinearLayout.HORIZONTAL
            headRow.gravity = Gravity.CENTER_VERTICAL
            headRow.addView(label("${slotEmoji(slot)} ${slot.title}", 19f, bold = true))
            headRow.addView(label("  Ур. $level/${Equipment.MAX_LEVEL}", 14f, color = dimColor))
            card.addView(headRow)
            card.addView(levelPips(level))
            card.addView(
                label("Бонус сейчас: ${Equipment.bonusText(gameClass, slot, level)}", 14f).apply {
                    setPadding(0, dp(8), 0, 0)
                }
            )

            if (level >= Equipment.MAX_LEVEL) {
                card.addView(
                    label("Максимальный уровень!", 15f, bold = true, color = okColor).apply {
                        setPadding(0, dp(10), 0, dp(2))
                    }
                )
            } else {
                card.addView(
                    label(
                        "Далее: ${Equipment.bonusText(gameClass, slot, level + 1)}",
                        14f,
                        color = dimColor
                    ).apply { setPadding(0, dp(2), 0, 0) }
                )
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

        layout.addView(secondaryButton("← Назад") { showMainMenu() })
        setScreen(scroll)
    }

    private fun slotEmoji(slot: EquipSlot): String = when (slot) {
        EquipSlot.WEAPON -> "⚔️"
        EquipSlot.ARMOR -> "🛡"
        EquipSlot.ACCESSORY -> "💍"
    }

    private fun levelPips(level: Int): LinearLayout {
        val row = LinearLayout(this)
        row.setPadding(0, dp(8), 0, 0)
        for (i in 0 until Equipment.MAX_LEVEL) {
            val pip = View(this)
            pip.layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply {
                setMargins(0, 0, dp(6), 0)
            }
            pip.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (i < level) goldColor else 0xFF39405F.toInt())
            }
            row.addView(pip)
        }
        return row
    }

    private fun showCampaign() {
        val (scroll, layout) = scrollScreen()
        layout.addView(title("🗺 Уровни"))
        layout.addView(subtitle("Проходите уровни по очереди — каждый следующий сильнее"))
        layout.addView(goldHeader())

        val progressCard = card()
        progressCard.addView(
            label("Прогресс кампании: ${profile.campaignCompleted} / ${Campaign.STAGE_COUNT}", 16f, bold = true)
        )
        progressCard.addView(
            xpBar(profile.campaignCompleted.toFloat() / Campaign.STAGE_COUNT, color = okColor)
        )
        layout.addView(progressCard)

        for (stage in Campaign.stages) {
            layout.addView(stageCard(stage))
        }

        layout.addView(secondaryButton("← Назад") { showMainMenu() })
        setScreen(scroll)
    }

    private fun stageCard(stage: CampaignStage): LinearLayout {
        val unlocked = profile.campaignStageUnlocked(stage.index)
        val completed = stage.index < profile.campaignCompleted
        val card = card(tint = if (!unlocked) 0xFF1B1F31.toInt() else null)
        if (!unlocked) card.alpha = 0.75f

        val headRow = LinearLayout(this)
        headRow.orientation = LinearLayout.HORIZONTAL
        headRow.gravity = Gravity.CENTER_VERTICAL

        val badge = TextView(this)
        badge.text = (stage.index + 1).toString()
        badge.textSize = 16f
        badge.setTypeface(null, Typeface.BOLD)
        badge.setTextColor(if (unlocked) white else lockColor)
        badge.gravity = Gravity.CENTER
        badge.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (completed) 0x2658D878.toInt() else 0xFF39405F.toInt())
            setStroke(dp(1), if (completed) 0x6658D878 else cardStroke)
        }
        badge.layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
            setMargins(0, 0, dp(12), 0)
        }
        headRow.addView(badge)

        val nameCol = LinearLayout(this)
        nameCol.orientation = LinearLayout.VERTICAL
        nameCol.addView(label(stage.name, 16f, bold = true, color = if (unlocked) white else dimColor))
        val enemy = ClassRegistry.byId(stage.enemyClassId)
        nameCol.addView(label("Враг: ${enemy.emoji} ${enemy.name}", 13f, color = dimColor))
        headRow.addView(nameCol)

        if (completed) {
            headRow.addView(label("  ✓", 16f, bold = true, color = okColor))
        }
        card.addView(headRow)

        card.addView(
            label(
                "HP ×${stage.hpMultiplier}  •  Урон ×${stage.damageMultiplier}  •  Скорость ×${stage.speedMultiplier}",
                13f,
                color = dimColor
            ).apply { setPadding(dp(52), dp(6), 0, 0) }
        )

        if (unlocked) {
            val replay = completed
            val gold = if (replay) stage.goldReward / 2 else stage.goldReward
            val xp = if (replay) stage.xpReward / 2 else stage.xpReward
            card.addView(
                label("Награда: $gold зол. + $xp XP", 14f, bold = true, color = goldColor).apply {
                    setPadding(dp(52), dp(4), 0, 0)
                }
            )
            card.addView(
                button(if (replay) "Пройти снова" else "▶ Играть") { startStage(stage.index) }
            )
        } else {
            card.addView(
                label("🔒 Пройдите предыдущий уровень, чтобы открыть", 13f, color = lockColor).apply {
                    setPadding(dp(52), dp(8), 0, 0)
                }
            )
        }

        return card
    }

    private fun showBosses() {
        val (scroll, layout) = scrollScreen()
        layout.addView(title("👹 Боссы"))
        layout.addView(subtitle("Боссы опаснее обычных соперников, зато платят намного больше"))
        layout.addView(goldHeader())

        for (boss in BossRegistry.all) {
            layout.addView(bossCard(boss))
        }

        layout.addView(secondaryButton("← Назад") { showMainMenu() })
        setScreen(scroll)
    }

    private fun bossCard(boss: Boss): LinearLayout {
        val card = card()
        val defeated = profile.hasDefeatedBoss(boss.id)

        val nameRow = LinearLayout(this)
        nameRow.orientation = LinearLayout.HORIZONTAL
        nameRow.gravity = Gravity.CENTER_VERTICAL
        nameRow.addView(avatarDot(boss.emoji, boss.color, 54, 24f))

        val nameCol = LinearLayout(this)
        nameCol.orientation = LinearLayout.VERTICAL
        nameCol.addView(label(boss.name, 19f, bold = true))
        if (defeated) {
            nameCol.addView(chip("✓ Побеждён", 0x2658D878, okColor).apply {
                setPadding(dp(8), dp(3), dp(8), dp(3))
            })
        }
        nameRow.addView(nameCol)
        card.addView(nameRow)

        card.addView(
            label(boss.description, 14f, color = dimColor).apply {
                setPadding(0, dp(8), 0, dp(4))
            }
        )

        val base = ClassRegistry.byId(boss.baseClassId)
        card.addView(statRow("Класс", "${base.emoji} ${base.name}"))
        card.addView(statRow("❤️ Здоровье", "×${boss.hpMultiplier}"))
        card.addView(statRow("🗡 Урон", "×${boss.damageMultiplier}"))
        card.addView(statRow("👟 Скорость", "×${boss.speedMultiplier}"))
        card.addView(statRow("Награда", "${boss.reward} зол. + ${boss.reward / 10} XP", goldColor))

        card.addView(button("⚔️ Вызвать на бой") { startBattle(boss.id) })
        return card
    }

    private fun showAppearance() {
        val (scroll, layout) = scrollScreen()
        layout.addView(title("🎭 Внешность"))

        val previewCard = card()
        previewCard.gravity = Gravity.CENTER_HORIZONTAL

        val gameClass = profile.selectedClass()
        val preview: View = if (Appearance.hasPhoto(this)) {
            heroAvatar(120)
        } else {
            avatarDot(gameClass.emoji, gameClass.color, 120, 52f).apply {
                layoutParams = LinearLayout.LayoutParams(dp(120), dp(120)).apply {
                    gravity = Gravity.CENTER
                    setMargins(0, dp(10), 0, dp(10))
                }
            }
        }
        previewCard.addView(preview)

        previewCard.addView(
            centered(label(
                if (Appearance.hasPhoto(this)) "Ваш герой выглядит как выбранное фото"
                else "Фото не выбрано — герой в цвете класса",
                14f,
                color = dimColor
            )).apply { setPadding(0, dp(6), 0, dp(6)) }
        )
        layout.addView(previewCard)

        layout.addView(
            button("📷 Выбрать фото из галереи") {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                startActivityForResult(intent, REQ_PICK_PHOTO)
            }
        )

        if (Appearance.hasPhoto(this)) {
            layout.addView(
                secondaryButton("Сбросить (вернуть цвет класса)") {
                    Appearance.clear(this)
                    showAppearance()
                }
            )
        }

        layout.addView(secondaryButton("← Назад") { showMainMenu() })
        setScreen(scroll)
    }

    private fun startBattle(bossId: String? = null) {
        val playerClass: GameClass = profile.selectedClass()
        val playerStats = playerStats(playerClass)
        currentBossId = bossId
        currentStageIndex = null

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

    private fun startStage(stageIndex: Int) {
        val playerClass: GameClass = profile.selectedClass()
        val playerStats = playerStats(playerClass)
        val stage = Campaign.byIndex(stageIndex)
        currentStageIndex = stageIndex
        currentBossId = null

        val view = GameView(
            context = this,
            playerClassId = playerClass.id,
            playerStats = playerStats,
            enemyClassId = stage.enemyClassId,
            boss = stage.toBoss()
        ) { result -> onBattleFinished(result) }

        battleView = view
        setScreen(view)
        view.start()
    }

    private fun onBattleFinished(result: BattleResult) {
        battleView = null

        val boss = currentBossId?.let { BossRegistry.byId(it) }
        val stage = currentStageIndex?.let { Campaign.byIndex(it) }
        currentBossId = null
        currentStageIndex = null

        val gold: Int
        val xp: Int

        if (stage != null) {
            val replay = stage.index < profile.campaignCompleted
            if (result == BattleResult.WIN) {
                gold = if (replay) stage.goldReward / 2 else stage.goldReward
                xp = if (replay) stage.xpReward / 2 else stage.xpReward
                profile.completeCampaignStage(stage.index)
            } else if (result == BattleResult.DRAW) {
                gold = Equipment.REWARD_FOR_DRAW
                xp = 10
            } else {
                gold = Equipment.REWARD_FOR_LOSS
                xp = 5
            }
        } else if (boss != null) {
            when (result) {
                BattleResult.WIN -> {
                    gold = boss.reward
                    xp = boss.reward / 10
                    profile.defeatBoss(boss.id)
                }
                BattleResult.DRAW -> {
                    gold = Equipment.REWARD_FOR_DRAW
                    xp = 10
                }
                else -> {
                    gold = Equipment.REWARD_FOR_BOSS_LOSS
                    xp = 5
                }
            }
        } else {
            when (result) {
                BattleResult.WIN -> {
                    gold = Equipment.rewardForWin(winStreak = 0)
                    xp = 25
                }
                BattleResult.DRAW -> {
                    gold = Equipment.REWARD_FOR_DRAW
                    xp = 10
                }
                else -> {
                    gold = Equipment.REWARD_FOR_LOSS
                    xp = 5
                }
            }
        }

        val before = profile.levelProgress.level
        profile.addGold(gold)
        profile.addXp(xp)
        val after = profile.levelProgress.level
        SaveState.save(this, profile)

        val message = if (after > before) {
            "Награда: $gold зол., $xp XP. Новый уровень: $after!"
        } else {
            "Награда: $gold зол., $xp XP"
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        showMainMenu()
    }

    companion object {
        private const val REQ_PICK_PHOTO = 1001
    }
}
