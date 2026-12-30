package com.arenaclash.game.game

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.arenaclash.game.data.Appearance
import com.arenaclash.game.data.AttackType
import com.arenaclash.game.data.Boss
import com.arenaclash.game.data.ClassRegistry
import com.arenaclash.game.data.EquipmentStats
import java.io.File
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class BattleResult { WIN, LOSE, DRAW }

class GameView(
    context: Activity,
    playerClassId: String,
    playerStats: EquipmentStats,
    enemyClassId: String,
    private val boss: Boss? = null,
    onFinished: (BattleResult) -> Unit
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private val playerClass = ClassRegistry.byId(playerClassId)
    private val enemyClass = ClassRegistry.byId(enemyClassId)

    private val world = GameWorld(
        arenaWidth = ClassRegistry.ARENA_WIDTH,
        arenaHeight = ClassRegistry.ARENA_HEIGHT,
        player = Fighter.create(playerClass, playerStats, isPlayer = true),
        enemy = if (boss != null) {
            Fighter.createBoss(boss, enemyClass)
        } else {
            Fighter.create(enemyClass, EquipmentStats(), isPlayer = false)
        },
        obstacles = defaultObstacles(),
        battleDurationSeconds = 90f
    )

    private val joystick = Joystick(baseX = 0f, baseY = 0f, baseRadius = 130f, knobRadius = 55f)
    private var attackButton = RectF()
    private var attackPointerId = -1
    private var wantAttack = false
    private var attackButtonPressed = false

    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    private var running = false
    private var thread: Thread? = null
    private var lastFrameNanos = 0L
    private var resultDelivered = false
    private var resultCountdown = -1f
    private var pendingResult: BattleResult? = null
    private val finishCallback = onFinished

    // Эффекты
    private val particles = mutableListOf<Particle>()
    private val floatTexts = mutableListOf<FloatText>()
    private var prevPlayerHp = world.player.hp
    private var prevEnemyHp = world.enemy.hp
    private val random = Random(System.currentTimeMillis())

    private class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var life: Float,
        val maxLife: Float,
        val color: Int,
        val radius: Float
    )

    private class FloatText(
        var x: Float,
        var y: Float,
        val text: String,
        val color: Int,
        var life: Float = 0.9f
    )

    // ==== Краски ====
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arenaFillPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, ClassRegistry.ARENA_WIDTH, ClassRegistry.ARENA_HEIGHT,
            0xFF2C3250.toInt(), 0xFF1B1F30.toInt(), Shader.TileMode.CLAMP
        )
    }
    private val arenaBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
        color = 0xFF59629A.toInt()
    }
    private val gridPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0x12FFFFFF
    }
    private val vignettePaint = Paint().apply {
        shader = RadialGradient(
            ClassRegistry.ARENA_WIDTH / 2f, ClassRegistry.ARENA_HEIGHT / 2f,
            ClassRegistry.ARENA_HEIGHT * 0.75f,
            intArrayOf(0x00000000, 0x42000000.toInt()),
            floatArrayOf(0.55f, 1f), Shader.TileMode.CLAMP
        )
    }
    private val obstacleFillPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, 0f, 1f,
            0xFF454E78.toInt(), 0xFF2B3150.toInt(), Shader.TileMode.CLAMP
        )
    }
    private val obstacleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = 0xFF6A74AC.toInt()
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x46000000 }
    private val backgroundPaint = Paint().apply { color = 0xFF0F1119.toInt() }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 42f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xF2FFFFFF.toInt()
        textSize = 30f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 34f
        typeface = Typeface.DEFAULT_BOLD
    }
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x730D101C.toInt() }
    private val hpBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6121522.toInt() }
    private val hpFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val joystickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = 0x59FFFFFF
    }
    private val joystickFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1AFFFFFF }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 55f, intArrayOf(0xFFFFFFFF.toInt(), 0xAABFC8E8.toInt()), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
    }
    private val buttonFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val buttonEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF26B6F.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 7f
    }
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF3C4.toInt() }
    private val slashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 12f
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    private val overlayPaint = Paint().apply { color = 0xB30D0F17.toInt() }
    private val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val photoRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = 0xFFFFC94D.toInt()
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val playerPhoto: Bitmap? = loadPlayerPhoto()

    private fun loadPlayerPhoto(): Bitmap? = runCatching {
        val file = File(context.filesDir, Appearance.FILE_NAME)
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }.getOrNull()

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun defaultObstacles(): List<Obstacle> = listOf(
        Obstacle(180f, 600f, 330f, 720f),
        Obstacle(670f, 600f, 820f, 720f),
        Obstacle(400f, 950f, 600f, 1030f)
    )

    fun start() {
        running = true
        lastFrameNanos = System.nanoTime()
        thread = Thread(this, "game-loop").apply { start() }
    }

    fun stop() {
        running = false
        try {
            thread?.join()
        } catch (_: InterruptedException) {
        }
        thread = null
    }

    override fun run() {
        while (running) {
            val now = System.nanoTime()
            val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastFrameNanos = now

            update(dt)
            val canvas: Canvas? = holder.lockCanvas()
            if (canvas != null) {
                try {
                    render(canvas)
                } finally {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
        }
    }

    private fun update(dt: Float) {
        if (resultDelivered) return

        updateEffects(dt)

        if (world.isOver) {
            if (resultCountdown < 0f) {
                pendingResult = when {
                    !world.enemy.alive -> BattleResult.WIN
                    !world.player.alive -> BattleResult.LOSE
                    else -> BattleResult.DRAW
                }
                spawnDeathEffects()
                resultCountdown = 2f
            } else {
                resultCountdown -= dt
                if (resultCountdown <= 0f && !resultDelivered) {
                    resultDelivered = true
                    val result = pendingResult ?: BattleResult.DRAW
                    (context as Activity).runOnUiThread { finishCallback(result) }
                }
            }
            return
        }

        val joyActive = joystick.isActive
        val moveX = if (joyActive) joystick.dirX else 0f
        val moveY = if (joyActive) joystick.dirY else 0f
        world.update(dt, moveX, moveY, wantAttack, faceTowardEnemyWhenIdle = true)

        detectDamage()
    }

    private fun detectDamage() {
        checkHpDrop(world.player, prevPlayerHp, playerClass.color, "Вы")
        checkHpDrop(world.enemy, prevEnemyHp, fighterColor(world.enemy), boss?.name ?: "Соперник")
        prevPlayerHp = world.player.hp
        prevEnemyHp = world.enemy.hp
    }

    private fun checkHpDrop(fighter: Fighter, prevHp: Int, color: Int, name: String) {
        if (fighter.hp >= prevHp) return
        val damage = prevHp - fighter.hp
        val side = if (fighter.isPlayer) -1f else 1f
        floatTexts.add(
            FloatText(
                x = fighter.x + side * fighter.radius * 0.4f,
                y = fighter.y - fighter.radius - 14f,
                text = "-$damage",
                color = 0xFFFF5A5A.toInt()
            )
        )
        spawnSparks(fighter.x, fighter.y, color, count = 8)
    }

    private fun spawnDeathEffects() {
        if (!world.player.alive) {
            spawnSparks(world.player.x, world.player.y, playerClass.color, count = 26)
            floatTexts.add(FloatText(world.player.x, world.player.y - 60f, "☠", 0xFFFFFFFF.toInt(), life = 1.4f))
        }
        if (!world.enemy.alive) {
            spawnSparks(world.enemy.x, world.enemy.y, fighterColor(world.enemy), count = 26)
            floatTexts.add(FloatText(world.enemy.x, world.enemy.y - 60f, "☠", 0xFFFFFFFF.toInt(), life = 1.4f))
        }
    }

    private fun spawnSparks(x: Float, y: Float, color: Int, count: Int) {
        for (i in 0 until count) {
            val angle = random.nextFloat() * 2f * Math.PI.toFloat()
            val speed = 60f + random.nextFloat() * 220f
            particles.add(
                Particle(
                    x = x, y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    life = 0.35f + random.nextFloat() * 0.4f,
                    maxLife = 0.75f,
                    color = color,
                    radius = 4f + random.nextFloat() * 5f
                )
            )
        }
    }

    private fun updateEffects(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= 0.92f
            p.vy *= 0.92f
        }
        val textIter = floatTexts.iterator()
        while (textIter.hasNext()) {
            val t = textIter.next()
            t.life -= dt
            t.y -= 70f * dt
            if (t.life <= 0f) textIter.remove()
        }
    }

    private fun fighterColor(fighter: Fighter): Int =
        fighter.colorOverride ?: fighter.gameClass.color

    private fun render(canvas: Canvas) {
        val viewW = width.toFloat()
        val viewH = height.toFloat()

        scale = min(viewW / world.arenaWidth, viewH / world.arenaHeight)
        offsetX = (viewW - world.arenaWidth * scale) / 2f
        offsetY = (viewH - world.arenaHeight * scale) / 2f

        canvas.drawPaint(backgroundPaint)

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        // Арена
        paint.isAntiAlias = true
        canvas.drawRoundRect(0f, 0f, world.arenaWidth, world.arenaHeight, 36f, 36f, arenaFillPaint)
        drawGrid(canvas)
        canvas.drawRoundRect(0f, 0f, world.arenaWidth, world.arenaHeight, 36f, 36f, arenaBorderPaint)

        for (obstacle in world.obstacles) {
            drawObstacle(canvas, obstacle)
        }

        drawProjectiles(canvas)
        drawEffects(canvas)

        drawFighter(canvas, world.enemy, boss?.name ?: "Соперник")
        drawFighter(canvas, world.player, "Вы")

        canvas.drawRoundRect(0f, 0f, world.arenaWidth, world.arenaHeight, 36f, 36f, vignettePaint)

        canvas.restore()

        drawHud(canvas)
        drawControls(canvas)
        drawResultOverlay(canvas, viewW, viewH)
    }

    private fun drawGrid(canvas: Canvas) {
        val step = 125f
        var x = step
        while (x < world.arenaWidth) {
            canvas.drawLine(x, 0f, x, world.arenaHeight, gridPaint)
            x += step
        }
        var y = step
        while (y < world.arenaHeight) {
            canvas.drawLine(0f, y, world.arenaWidth, y, gridPaint)
            y += step
        }
    }

    private fun drawObstacle(canvas: Canvas, obstacle: Obstacle) {
        obstacleFillPaint.shader = LinearGradient(
            0f, obstacle.top, 0f, obstacle.bottom,
            0xFF4A5482.toInt(), 0xFF2A3050.toInt(), Shader.TileMode.CLAMP
        )
        val r = 22f
        canvas.drawRect(
            obstacle.left + 8f, obstacle.bottom + 2f,
            obstacle.right + 8f, obstacle.bottom + 14f, shadowPaint
        )
        canvas.drawRoundRect(
            obstacle.left, obstacle.top, obstacle.right, obstacle.bottom, r, r, obstacleFillPaint
        )
        canvas.drawRoundRect(
            obstacle.left, obstacle.top, obstacle.right, obstacle.bottom, r, r, obstacleBorderPaint
        )
    }

    private fun drawFighter(canvas: Canvas, fighter: Fighter, label: String) {
        val color = fighterColor(fighter)

        if (!fighter.alive) {
            shadowPaint.alpha = 0x46
            canvas.drawCircle(fighter.x + 4f, fighter.y + 8f, fighter.radius, shadowPaint)
            paint.color = 0xFF333A55.toInt()
            canvas.drawCircle(fighter.x, fighter.y, fighter.radius, paint)
            namePaint.color = 0xFF6E7590.toInt()
            canvas.drawText(label, fighter.x, fighter.y - fighter.radius - 42f, namePaint)
            namePaint.color = 0xF2FFFFFF.toInt()
            return
        }

        // Тень под бойцом
        shadowPaint.alpha = 0x46
        canvas.drawCircle(fighter.x + 5f, fighter.y + 10f, fighter.radius * 0.95f, shadowPaint)

        val photo = if (fighter.isPlayer) playerPhoto else null
        if (photo != null) {
            canvas.save()
            val clip = Path().apply {
                addCircle(fighter.x, fighter.y, fighter.radius, Path.Direction.CCW)
            }
            canvas.clipPath(clip)
            canvas.drawBitmap(
                photo,
                null,
                RectF(
                    fighter.x - fighter.radius,
                    fighter.y - fighter.radius,
                    fighter.x + fighter.radius,
                    fighter.y + fighter.radius
                ),
                photoPaint
            )
            canvas.restore()
            if (fighter.hitFlashLeft > 0f) {
                paint.color = flashPaint.color
                paint.alpha = 130
                canvas.drawCircle(fighter.x, fighter.y, fighter.radius, paint)
                paint.alpha = 255
            }
            canvas.drawCircle(fighter.x, fighter.y, fighter.radius, photoRingPaint)
        } else {
            // Объёмный корпус: градиент от светлого к базовому цвету
            paint.shader = RadialGradient(
                fighter.x - fighter.radius * 0.35f,
                fighter.y - fighter.radius * 0.4f,
                fighter.radius * 1.7f,
                intArrayOf(lighten(color, 0.55f), color, darken(color, 0.35f)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(fighter.x, fighter.y, fighter.radius, paint)
            paint.shader = null

            if (fighter.hitFlashLeft > 0f) {
                paint.color = flashPaint.color
                paint.alpha = 150
                canvas.drawCircle(fighter.x, fighter.y, fighter.radius, paint)
                paint.alpha = 255
            }

            // Контур
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            paint.color = darken(color, 0.55f)
            canvas.drawCircle(fighter.x, fighter.y, fighter.radius, paint)
            paint.style = Paint.Style.FILL

            // Глаза по направлению взгляда
            if (fighter.hitFlashLeft <= 0f) {
                paint.color = Color.WHITE
                val fx = cos(fighter.facingAngle).toFloat()
                val fy = sin(fighter.facingAngle).toFloat()
                val px = -fy
                val py = fx
                val ex = fighter.x + fx * fighter.radius * 0.45f
                val ey = fighter.y + fy * fighter.radius * 0.45f
                val eyeOffset = fighter.radius * 0.32f
                val eyeR = if (fighter.radius > 45f) 7f else 5f
                canvas.drawCircle(ex + px * eyeOffset, ey + py * eyeOffset, eyeR, paint)
                canvas.drawCircle(ex - px * eyeOffset, ey - py * eyeOffset, eyeR, paint)
                paint.color = 0xFF14161F.toInt()
                val pupil = eyeR * 0.5f
                canvas.drawCircle(ex + fx * 2f + px * eyeOffset, ey + fy * 2f + py * eyeOffset, pupil, paint)
                canvas.drawCircle(ex + fx * 2f - px * eyeOffset, ey + fy * 2f - py * eyeOffset, pupil, paint)
            }
        }

        // Анимация атаки
        if (fighter.attackAnimLeft > 0f && fighter.gameClass.attackType == AttackType.MELEE) {
            val progress = fighter.attackAnimLeft / 0.25f
            slashPaint.alpha = (190 * progress.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
            val reach = fighter.gameClass.attackRange
            canvas.drawArc(
                fighter.x - reach, fighter.y - reach,
                fighter.x + reach, fighter.y + reach,
                Math.toDegrees(fighter.facingAngle).toFloat() - 40f,
                80f, false, slashPaint
            )
            slashPaint.alpha = 255
        } else if (fighter.attackAnimLeft > 0f && fighter.gameClass.attackType == AttackType.RANGED) {
            // Вспышка выстрела
            val fx = cos(fighter.facingAngle).toFloat()
            val fy = sin(fighter.facingAngle).toFloat()
            val flashX = fighter.x + fx * (fighter.radius + 12f)
            val flashY = fighter.y + fy * (fighter.radius + 12f)
            paint.color = flashPaint.color
            paint.alpha = 200
            canvas.drawCircle(flashX, flashY, 14f, paint)
            paint.alpha = 255
        }

        drawHpBar(canvas, fighter, color)
        canvas.drawText(label, fighter.x, fighter.y - fighter.radius - 42f, namePaint)
    }

    private fun drawHpBar(canvas: Canvas, fighter: Fighter, color: Int) {
        val barW = (fighter.radius * 2.6f).coerceAtLeast(110f)
        val barH = 13f
        val barX = fighter.x - barW / 2
        val barY = fighter.y - fighter.radius - 32f
        val ratio = (fighter.hp.toFloat() / fighter.maxHp.toFloat()).coerceIn(0f, 1f)

        canvas.drawRoundRect(barX, barY, barX + barW, barY + barH, barH / 2, barH / 2, hpBackPaint)

        hpFillPaint.color = hpColor(ratio, baseColor = color)
        if (ratio > 0f) {
            val fillW = barW * ratio
            canvas.drawRoundRect(barX, barY, barX + fillW, barY + barH, barH / 2, barH / 2, hpFillPaint)
        }
    }

    private fun hpColor(ratio: Float, baseColor: Int): Int = when {
        ratio > 0.55f -> 0xFF58D878.toInt()
        ratio > 0.25f -> 0xFFFFC94D.toInt()
        else -> 0xFFFF5A5A.toInt()
    }

    private fun drawProjectiles(canvas: Canvas) {
        for (p in world.projectiles) {
            // Свечение
            paint.color = p.color
            paint.alpha = 70
            canvas.drawCircle(p.x, p.y, p.radius * 2.4f, paint)
            paint.alpha = 160
            canvas.drawCircle(p.x, p.y, p.radius * 1.5f, paint)
            paint.alpha = 255
            canvas.drawCircle(p.x, p.y, p.radius, paint)
            paint.color = Color.WHITE
            paint.alpha = 220
            canvas.drawCircle(p.x - p.radius * 0.2f, p.y - p.radius * 0.2f, p.radius * 0.4f, paint)
            paint.alpha = 255
        }
    }

    private fun drawEffects(canvas: Canvas) {
        for (p in particles) {
            particlePaint.color = p.color
            particlePaint.alpha = (255 * (p.life / p.maxLife).coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
            canvas.drawCircle(p.x, p.y, p.radius, particlePaint)
        }
        particlePaint.alpha = 255
        for (t in floatTexts) {
            val alpha = (255 * (t.life / 0.9f).coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
            textPaint.color = t.color
            textPaint.alpha = alpha
            textPaint.textSize = 44f
            canvas.drawText(t.text, t.x, t.y, textPaint)
        }
        textPaint.alpha = 255
        textPaint.textSize = 42f
        textPaint.color = Color.WHITE
    }

    private fun drawHud(canvas: Canvas) {
        val viewW = width.toFloat()

        // Панель игрока
        drawTopBar(
            canvas,
            x = 20f,
            name = "Вы",
            fighter = world.player,
            color = playerClass.color,
            alignLeft = true,
            barW = min(viewW * 0.36f, 420f)
        )
        // Панель соперника
        drawTopBar(
            canvas,
            x = viewW - 20f,
            name = boss?.name ?: "Соперник",
            fighter = world.enemy,
            color = fighterColor(world.enemy),
            alignLeft = false,
            barW = min(viewW * 0.36f, 420f)
        )

        // Таймер
        val seconds = world.timeLeft.toInt()
        val timeText = "%d:%02d".format(seconds / 60, seconds % 60)
        hudTextPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 36f
        val tw = textPaint.measureText(timeText)
        val pillW = tw + 56f
        canvas.drawRoundRect(viewW / 2f - pillW / 2f, 18f, viewW / 2f + pillW / 2f, 78f, 30f, 30f, panelPaint)
        canvas.drawText(timeText, viewW / 2f, 60f, textPaint)
        textPaint.textSize = 42f
    }

    private fun drawTopBar(
        canvas: Canvas,
        x: Float,
        name: String,
        fighter: Fighter,
        color: Int,
        alignLeft: Boolean,
        barW: Float
    ) {
        val barH = 26f
        val nameY = 52f
        val barY = 68f
        val left = if (alignLeft) x else x - barW
        val right = if (alignLeft) x + barW else x

        val ratio = (fighter.hp.toFloat() / fighter.maxHp.toFloat()).coerceIn(0f, 1f)

        // Фон полоски HP
        canvas.drawRoundRect(left, barY, right, barY + barH, barH / 2, barH / 2, hpBackPaint)
        if (ratio > 0f) {
            hpFillPaint.color = hpColor(ratio, color)
            val fillW = barW * ratio
            val fillLeft = if (alignLeft) left else right - fillW
            val fillRight = if (alignLeft) left + fillW else right
            canvas.drawRoundRect(fillLeft, barY, fillRight, barY + barH, barH / 2, barH / 2, hpFillPaint)
        }

        // Имя + HP
        hudTextPaint.textAlign = if (alignLeft) Paint.Align.LEFT else Paint.Align.RIGHT
        val labelX = if (alignLeft) left else right
        val text = "$name  ${fighter.hp}/${fighter.maxHp}"
        // Тень текста
        hudTextPaint.alpha = 140
        canvas.drawText(text, labelX + 2f, nameY + 2f, hudTextPaint)
        hudTextPaint.alpha = 255
        canvas.drawText(text, labelX, nameY, hudTextPaint)
    }

    private fun drawControls(canvas: Canvas) {
        val viewW = width.toFloat()
        val viewH = height.toFloat()

        if (joystick.baseX == 0f) {
            joystick.reposition(190f, viewH - 190f)
        }

        canvas.drawCircle(joystick.baseX, joystick.baseY, joystick.baseRadius, joystickFillPaint)
        canvas.drawCircle(joystick.baseX, joystick.baseY, joystick.baseRadius, joystickPaint)
        if (!joystick.isActive) {
            canvas.drawCircle(joystick.baseX, joystick.baseY, joystick.knobRadius, knobPaint)
        } else {
            canvas.drawCircle(joystick.knobX, joystick.knobY, joystick.knobRadius, knobPaint)
        }

        val btnR = 95f
        attackButton = RectF(viewW - 24f - btnR * 2, viewH - 24f - btnR * 2, viewW - 24f, viewH - 24f)
        val cx = attackButton.centerX()
        val cy = attackButton.centerY()

        buttonFillPaint.shader = RadialGradient(
            cx, cy - 20f, btnR * 1.4f,
            if (attackButtonPressed) {
                intArrayOf(0xE6FF7A7E.toInt(), 0x99C93A40.toInt())
            } else {
                intArrayOf(0xB3E5484D.toInt(), 0x66B2383D.toInt())
            },
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, btnR, buttonFillPaint)
        canvas.drawCircle(cx, cy, btnR, buttonEdgePaint)
        textPaint.textSize = 40f
        canvas.drawText("АТАКА", cx, cy + 14f, textPaint)
        textPaint.textSize = 42f
    }

    private fun drawResultOverlay(canvas: Canvas, viewW: Float, viewH: Float) {
        val result = pendingResult ?: return

        canvas.drawRect(0f, 0f, viewW, viewH, overlayPaint)

        val (text, color) = when (result) {
            BattleResult.WIN -> "ПОБЕДА!" to 0xFF58D878.toInt()
            BattleResult.LOSE -> "ПОРАЖЕНИЕ" to 0xFFFF5A5A.toInt()
            BattleResult.DRAW -> "НИЧЬЯ" to 0xFFBFC8E8.toInt()
        }
        textPaint.color = color
        textPaint.textSize = 96f
        canvas.drawText(text, viewW / 2f, viewH / 2f - 20f, textPaint)
        textPaint.textSize = 36f
        textPaint.color = 0xCCFFFFFF.toInt()
        canvas.drawText("Возвращаемся в меню…", viewW / 2f, viewH / 2f + 50f, textPaint)
        textPaint.textSize = 42f
        textPaint.color = Color.WHITE
    }

    private fun lighten(color: Int, fraction: Float): Int {
        val r = (color shr 16 and 0xFF)
        val g = (color shr 8 and 0xFF)
        val b = (color and 0xFF)
        val mix = { c: Int -> (c + ((255 - c) * fraction).toInt()).coerceAtMost(255) }
        return 0xFF000000.toInt() or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
    }

    private fun darken(color: Int, fraction: Float): Int {
        val r = (color shr 16 and 0xFF)
        val g = (color shr 8 and 0xFF)
        val b = (color and 0xFF)
        val mix = { c: Int -> (c * (1f - fraction)).toInt().coerceIn(0, 255) }
        return 0xFF000000.toInt() or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    val x = event.getX(i)
                    val y = event.getY(i)
                    if (attackPointerId == -1 && attackButton.contains(x, y)) {
                        attackPointerId = id
                        wantAttack = true
                        attackButtonPressed = true
                    } else if (joystick.pointerId == -1 && !attackButton.contains(x, y)) {
                        joystick.start(id, x, y)
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    if (id == joystick.pointerId) joystick.drag(event.getX(i), event.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(event.actionIndex)
                if (id == joystick.pointerId) joystick.stop()
                if (id == attackPointerId) {
                    attackPointerId = -1
                    wantAttack = false
                    attackButtonPressed = false
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                joystick.stop()
                attackPointerId = -1
                wantAttack = false
                attackButtonPressed = false
            }
        }
        return true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {}

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stop()
    }
}
