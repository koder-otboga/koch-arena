package com.arenaclash.game.game

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.arenaclash.game.data.Appearance
import com.arenaclash.game.data.AttackType
import com.arenaclash.game.data.Boss
import com.arenaclash.game.data.ClassRegistry
import com.arenaclash.game.data.EquipmentStats
import java.io.File
import kotlin.math.min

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

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arenaBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = 0xFF565F7A.toInt()
    }
    private val arenaFillPaint = Paint().apply { color = 0xFF232739.toInt() }
    private val obstaclePaint = Paint().apply { color = 0xFF3A415C.toInt() }
    private val backgroundPaint = Paint().apply { color = 0xFF14161F.toInt() }
    private val hpBackPaint = Paint().apply { color = 0xFF55151B.toInt() }
    private val hpFillPaint = Paint().apply { color = 0xFF54D06A.toInt() }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 42f
        textAlign = Paint.Align.CENTER
    }
    private val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 34f
    }
    private val joystickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = 0x66FFFFFF
    }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt() }
    private val buttonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x66E5484D
        style = Paint.Style.FILL
    }
    private val buttonEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE5484D.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFCC.toInt() }
    private val slashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = Color.WHITE
    }
    private val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val photoRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.WHITE
    }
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

        if (world.isOver) {
            if (resultCountdown < 0f) {
                pendingResult = when {
                    !world.enemy.alive -> BattleResult.WIN
                    !world.player.alive -> BattleResult.LOSE
                    else -> BattleResult.DRAW
                }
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
    }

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

        canvas.drawRect(0f, 0f, world.arenaWidth, world.arenaHeight, arenaFillPaint)
        canvas.drawRect(0f, 0f, world.arenaWidth, world.arenaHeight, arenaBorderPaint)

        for (obstacle in world.obstacles) {
            canvas.drawRect(obstacle.left, obstacle.top, obstacle.right, obstacle.bottom, obstaclePaint)
        }

        drawProjectile(canvas)

        drawFighter(canvas, world.enemy, boss?.name ?: "Соперник")
        drawFighter(canvas, world.player, "Вы")

        canvas.restore()

        drawHud(canvas)
        drawControls(canvas)

        pendingResult?.let { result ->
            val text = when (result) {
                BattleResult.WIN -> "ПОБЕДА!"
                BattleResult.LOSE -> "ПОРАЖЕНИЕ"
                BattleResult.DRAW -> "НИЧЬЯ"
            }
            textPaint.textSize = 96f
            canvas.drawText(text, viewW / 2f, viewH / 2f, textPaint)
            textPaint.textSize = 42f
        }
    }

    private fun drawFighter(canvas: Canvas, fighter: Fighter, label: String) {
        if (!fighter.alive) {
            paint.color = 0xFF3A3F52.toInt()
            canvas.drawCircle(fighter.x, fighter.y, fighter.radius, paint)
            return
        }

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
            paint.color = if (fighter.hitFlashLeft > 0f) flashPaint.color else (fighter.colorOverride ?: fighter.gameClass.color)
            canvas.drawCircle(fighter.x, fighter.y, fighter.radius, paint)

            paint.color = if (fighter.hitFlashLeft > 0f) flashPaint.color else Color.BLACK
            val eyeR = 5f
            val ex = (fighter.x + kotlin.math.cos(fighter.facingAngle).toFloat() * fighter.radius * 0.55f)
            val ey = (fighter.y + kotlin.math.sin(fighter.facingAngle).toFloat() * fighter.radius * 0.55f)
            canvas.drawCircle(ex, ey, eyeR, paint)
        }

        if (fighter.attackAnimLeft > 0f && fighter.gameClass.attackType == AttackType.MELEE) {
            slashPaint.color = Color.WHITE
            val reach = fighter.gameClass.attackRange
            canvas.drawArc(
                fighter.x - reach, fighter.y - reach,
                fighter.x + reach, fighter.y + reach,
                Math.toDegrees(fighter.facingAngle).toFloat() - 40f,
                80f, false, slashPaint
            )
        }

        val barW = 110f
        val barH = 12f
        val barX = fighter.x - barW / 2
        val barY = fighter.y - fighter.radius - 30f
        canvas.drawRect(barX, barY, barX + barW, barY + barH, hpBackPaint)
        val ratio = fighter.hp.toFloat() / fighter.maxHp.toFloat()
        canvas.drawRect(barX, barY, barX + barW * ratio, barY + barH, hpFillPaint)

        hudTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, fighter.x, barY - 10f, hudTextPaint)
    }

    private fun drawProjectile(canvas: Canvas) {
        for (p in world.projectiles) {
            paint.color = p.color
            canvas.drawCircle(p.x, p.y, p.radius, paint)
        }
    }

    private fun drawHud(canvas: Canvas) {
        val viewW = width.toFloat()

        hudTextPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Вы: ${world.player.hp}/${world.player.maxHp}", 24f, 48f, hudTextPaint)
        hudTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${boss?.name ?: "Соперник"}: ${world.enemy.hp}/${world.enemy.maxHp}", viewW - 24f, 48f, hudTextPaint)

        hudTextPaint.textAlign = Paint.Align.CENTER
        val seconds = world.timeLeft.toInt()
        canvas.drawText("%d:%02d".format(seconds / 60, seconds % 60), viewW / 2f, 48f, hudTextPaint)
    }

    private fun drawControls(canvas: Canvas) {
        val viewW = width.toFloat()
        val viewH = height.toFloat()

        if (joystick.baseX == 0f) {
            joystick.reposition(190f, viewH - 190f)
        }

        canvas.drawCircle(joystick.baseX, joystick.baseY, joystick.baseRadius, joystickPaint)
        if (!joystick.isActive) {
            canvas.drawCircle(joystick.baseX, joystick.baseY, joystick.knobRadius, knobPaint)
        } else {
            canvas.drawCircle(joystick.knobX, joystick.knobY, joystick.knobRadius, knobPaint)
        }

        val btnR = 95f
        attackButton = RectF(viewW - 24f - btnR * 2, viewH - 24f - btnR * 2, viewW - 24f, viewH - 24f)
        canvas.drawCircle(attackButton.centerX(), attackButton.centerY(), btnR, buttonPaint)
        canvas.drawCircle(attackButton.centerX(), attackButton.centerY(), btnR, buttonEdgePaint)
        textPaint.textSize = 40f
        canvas.drawText("АТАКА", attackButton.centerX(), attackButton.centerY() + 14f, textPaint)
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
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                joystick.stop()
                attackPointerId = -1
                wantAttack = false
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
