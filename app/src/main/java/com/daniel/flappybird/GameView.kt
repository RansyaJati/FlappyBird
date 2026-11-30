package com.daniel.flappybird

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.random.Random

enum class GameState { READY, HOW_TO_PLAY, PLAYING, GAME_OVER }

class GameView(context: Context) : SurfaceView(context),
    SurfaceHolder.Callback, Choreographer.FrameCallback {

    private val prefs: SharedPreferences = context.getSharedPreferences("FlappyBirdPrefs", Context.MODE_PRIVATE)
    private val soundManager = SoundManager()
    private val choreographer = Choreographer.getInstance()

    @Volatile private var isPlaying = false
    private var lastFrameNs = 0L

    private var screenWidth  = 1f
    private var screenHeight = 1f
    private var groundHeight = 1f

    private var bird: Bird? = null
    private val pipes = mutableListOf<Pipe>()

    private var gameState    = GameState.READY
    private var score        = 0
    private var bestScore    = prefs.getInt("best_score", 0)
    private var frameCount   = 0f
    private var flashAlpha   = 0
    private var gameOverTime = 0L

    private var groundOffset  = 0f
    private val pipeSpeed     = 420f
    private val pipeSpawnDist = 480f
    private var nextPipeX     = 0f

    // ---- Paints ----
    private val skyPaint         = Paint()
    private val groundPaint      = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(222, 216, 149) }
    private val grassPaint       = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(115, 191, 46) }
    private val grassStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(156, 222, 85) }
    private val grassDivPaint    = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(85,148,30); strokeWidth=4f }
    private val cloudPaint       = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(160,255,255,255) }
    private val bushPaint        = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80,115,191,46) }
    private val scoreTextPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val scoreShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE; strokeWidth = 10f }
    private val titlePaint       = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val subPaint         = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val cardPaint        = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230,225,175) }
    private val cardBorderPaint  = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(80,60,30); style = Paint.Style.STROKE; strokeWidth = 6f }
    private val btnPaint         = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235,110,45) }
    private val btnTextPaint     = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val labelPaint       = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(200,100,30); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.LEFT }
    private val numPaint         = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(60,40,20); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.RIGHT }
    private val dividerPaint     = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60,0,0,0); strokeWidth=3f }
    private val medalPaint       = Paint(Paint.ANTI_ALIAS_FLAG)
    private val medalBorder      = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(100,70,20); style = Paint.Style.STROKE; strokeWidth = 4f }

    // How to Play paints
    private val overlayPaint     = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 0, 0, 0) }
    private val htpCardPaint     = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 248, 220) }
    private val htpTitlePaint    = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(235, 110, 45); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val htpTextPaint     = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(60, 40, 20); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.LEFT }
    private val htpIconPaint     = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 110, 45) }
    private val htpGreenPaint    = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 180, 40) }
    private val htpBtnPaint      = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(80, 170, 60) }
    private val htpCardRect      = RectF()
    private val htpBtnRect       = RectF()
    private var howToPlayBtnRect = RectF()
    private var htpStartBtnRect  = RectF()

    private val cardRect       = RectF()
    private val btnRect        = RectF()
    private val stripePath     = Path()
    private var restartBtnRect = RectF()

    init { holder.addCallback(this); isFocusable = true }

    override fun surfaceCreated(holder: SurfaceHolder) {
        screenWidth  = width.toFloat()
        screenHeight = height.toFloat()
        groundHeight = screenHeight * 0.16f
        nextPipeX    = screenWidth + 200f
        setupSky()
        resetGame(fullReset = true)
        resume()
    }

    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) {
        screenWidth = w.toFloat(); screenHeight = hh.toFloat()
        groundHeight = screenHeight * 0.16f; setupSky()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) { pause() }

    private fun setupSky() {
        skyPaint.shader = LinearGradient(0f, 0f, 0f, screenHeight - groundHeight,
            Color.rgb(78,192,202), Color.rgb(180,230,240), Shader.TileMode.CLAMP)
    }

    fun resume() {
        if (!isPlaying) {
            isPlaying = true; lastFrameNs = System.nanoTime()
            choreographer.postFrameCallback(this)
        }
    }

    fun pause() { isPlaying = false; choreographer.removeFrameCallback(this) }

    override fun doFrame(frameTimeNanos: Long) {
        if (!isPlaying) return
        val dt = ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = frameTimeNanos
        update(dt); drawFrame()
        choreographer.postFrameCallback(this)
    }

    private fun resetGame(fullReset: Boolean = false) {
        val bx = screenWidth * 0.28f; val by = (screenHeight - groundHeight) * 0.5f
        val br = (screenWidth * 0.05f).coerceIn(24f, 36f)
        if (bird == null) bird = Bird(bx, by, br)
        else { bird!!.x = bx; bird!!.y = by; bird!!.velocity = 0f; bird!!.rotation = 0f }
        pipes.clear(); nextPipeX = screenWidth + 200f
        score = 0; flashAlpha = 0; frameCount = 0f
        if (fullReset) gameState = GameState.READY
    }

    private fun update(dt: Float) {
        frameCount += 1f
        val b = bird ?: return
        when (gameState) {
            GameState.READY, GameState.HOW_TO_PLAY -> {
                b.hoverUpdate(frameCount)
                groundOffset = (groundOffset + pipeSpeed * dt) % 40f
            }
            GameState.PLAYING -> { b.update(dt); groundOffset = (groundOffset + pipeSpeed * dt) % 40f; updatePipes(dt); checkCollisions() }
            GameState.GAME_OVER -> { if (b.y + b.radius < screenHeight - groundHeight) b.updateDead(dt) }
        }
        if (flashAlpha > 0) flashAlpha = (flashAlpha - 20).coerceAtLeast(0)
    }

    private fun updatePipes(dt: Float) {
        val b     = bird ?: return
        val pipeW = screenWidth * 0.16f
        val gap   = screenHeight * 0.24f
        val move  = pipeSpeed * dt

        // Geser semua pipa
        val it = pipes.iterator()
        while (it.hasNext()) {
            val pipe = it.next()
            pipe.update(move)
            if (!pipe.passed && pipe.x + pipe.width < b.x) {
                pipe.passed = true; score++; soundManager.playPoint()
                if (score > bestScore) { bestScore = score; prefs.edit().putInt("best_score", bestScore).apply() }
            }
            if (pipe.x + pipe.width < -60f) it.remove()
        }

        // Geser posisi spawn berikutnya
        nextPipeX -= move

        // Spawn pipa baru jika sudah waktunya
        if (nextPipeX <= screenWidth) {
            val minH = 120f
            val maxH = (screenHeight - groundHeight) - gap - minH
            pipes.add(Pipe(screenWidth + pipeW, minH + Random.nextFloat() * (maxH - minH), gap, screenHeight - groundHeight, pipeW))
            nextPipeX = screenWidth + pipeW + pipeSpawnDist
        }
    }

    private fun checkCollisions() {
        val b = bird ?: return
        if (b.y - b.radius <= 0f) { b.y = b.radius; b.velocity = 0f }
        if (b.y + b.radius >= screenHeight - groundHeight) { triggerGameOver(); return }
        for (pipe in pipes) if (pipe.collidesWith(b.x, b.y, b.radius)) { triggerGameOver(); return }
    }

    private fun triggerGameOver() {
        gameState = GameState.GAME_OVER; gameOverTime = System.currentTimeMillis()
        flashAlpha = 220; soundManager.playHit(); soundManager.playDie()
    }

    private fun drawFrame() {
        if (!holder.surface.isValid) return
        val canvas: Canvas = holder.lockCanvas() ?: return
        try {
            canvas.drawRect(0f, 0f, screenWidth, screenHeight - groundHeight, skyPaint)
            drawScenery(canvas)
            for (pipe in pipes) pipe.draw(canvas)
            drawGround(canvas)
            bird?.draw(canvas)
            when (gameState) {
                GameState.READY       -> drawReadyUI(canvas)
                GameState.HOW_TO_PLAY -> drawHowToPlayUI(canvas)
                GameState.PLAYING     -> drawScoreUI(canvas)
                GameState.GAME_OVER   -> drawGameOverUI(canvas)
            }
            if (flashAlpha > 0) canvas.drawColor(Color.argb(flashAlpha, 255, 255, 255))
        } finally { holder.unlockCanvasAndPost(canvas) }
    }

    private fun drawScenery(canvas: Canvas) {
        val gy = screenHeight - groundHeight; val br = screenWidth * 0.15f; var bx = 0f
        while (bx < screenWidth + br) { canvas.drawCircle(bx, gy, br, bushPaint); bx += br * 1.5f }
        drawCloud(canvas, screenWidth * 0.2f, gy * 0.25f, 60f)
        drawCloud(canvas, screenWidth * 0.75f, gy * 0.45f, 80f)
        drawCloud(canvas, screenWidth * 0.5f, gy * 0.70f, 50f)
    }

    private fun drawCloud(canvas: Canvas, x: Float, y: Float, s: Float) {
        canvas.drawCircle(x, y, s*0.5f, cloudPaint)
        canvas.drawCircle(x+s*0.35f, y-s*0.15f, s*0.6f, cloudPaint)
        canvas.drawCircle(x+s*0.7f, y, s*0.45f, cloudPaint)
    }

    private fun drawGround(canvas: Canvas) {
        val top = screenHeight - groundHeight; val gh = 24f
        canvas.drawRect(0f, top, screenWidth, screenHeight, groundPaint)
        canvas.drawRect(0f, top, screenWidth, top + gh, grassPaint)
        val sw = 20f; var sx = -groundOffset
        while (sx < screenWidth + sw * 2) {
            stripePath.rewind()
            stripePath.moveTo(sx, top); stripePath.lineTo(sx+sw*0.7f, top)
            stripePath.lineTo(sx, top+gh); stripePath.lineTo(sx-sw*0.7f, top+gh)
            stripePath.close(); canvas.drawPath(stripePath, grassStripePaint)
            sx += sw * 1.8f
        }
        canvas.drawLine(0f, top+gh, screenWidth, top+gh, grassDivPaint)
    }

    private fun drawScoreUI(canvas: Canvas) {
        val cx = screenWidth * 0.5f; val y = screenHeight * 0.12f; val ts = screenWidth * 0.16f
        scoreTextPaint.textSize = ts; scoreShadowPaint.textSize = ts
        canvas.drawText("$score", cx, y, scoreShadowPaint)
        canvas.drawText("$score", cx, y, scoreTextPaint)
    }

    private fun drawReadyUI(canvas: Canvas) {
        val cx = screenWidth * 0.5f; val ty = screenHeight * 0.22f
        titlePaint.textSize = screenWidth * 0.09f; subPaint.textSize = screenWidth * 0.05f
        canvas.drawText("FLAPPY BIRD", cx, ty, titlePaint)
        canvas.drawText("TAP TO START", cx, ty + 70f, subPaint)
        canvas.drawText("Best: $bestScore", cx, ty + 130f, subPaint)

        // Tombol "How to Play?"
        val btnW = screenWidth * 0.6f; val btnH = 70f
        val btnTop = screenHeight * 0.55f
        howToPlayBtnRect.set(cx - btnW/2f, btnTop, cx + btnW/2f, btnTop + btnH)
        htpBtnPaint.color = Color.rgb(80, 170, 60)
        canvas.drawRoundRect(howToPlayBtnRect, 14f, 14f, htpBtnPaint)
        canvas.drawRoundRect(howToPlayBtnRect, 14f, 14f, cardBorderPaint)
        btnTextPaint.textSize = screenWidth * 0.055f
        canvas.drawText("❓ How to Play", cx, btnTop + 46f, btnTextPaint)
    }

    private fun drawHowToPlayUI(canvas: Canvas) {
        val cx = screenWidth * 0.5f

        // Overlay gelap
        canvas.drawRect(0f, 0f, screenWidth, screenHeight, overlayPaint)

        // Card
        val cw = screenWidth * 0.88f; val ch = screenHeight * 0.68f
        val cy = screenHeight * 0.46f
        htpCardRect.set(cx - cw/2f, cy - ch/2f, cx + cw/2f, cy + ch/2f)
        canvas.drawRoundRect(htpCardRect, 28f, 28f, htpCardPaint)
        canvas.drawRoundRect(htpCardRect, 28f, 28f, cardBorderPaint)

        // Judul
        htpTitlePaint.textSize = screenWidth * 0.08f
        canvas.drawText("HOW TO PLAY", cx, htpCardRect.top + 80f, htpTitlePaint)

        // Garis pemisah
        val lx1 = htpCardRect.left + 40f; val lx2 = htpCardRect.right - 40f
        canvas.drawLine(lx1, htpCardRect.top + 100f, lx2, htpCardRect.top + 100f, dividerPaint)

        // Item panduan
        htpTextPaint.textSize = screenWidth * 0.042f
        val iconSize = 32f
        val textX = htpCardRect.left + 90f
        val iconX = htpCardRect.left + 52f
        val lineH = screenHeight * 0.085f
        var rowY = htpCardRect.top + 160f

        // 1. Tap to flap
        drawHtpIcon(canvas, iconX, rowY - iconSize * 0.4f, iconSize, "tap")
        canvas.drawText("Tap the screen to", textX, rowY, htpTextPaint)
        canvas.drawText("make the bird flap", textX, rowY + 44f, htpTextPaint)
        rowY += lineH + 44f

        // 2. Avoid pipes
        drawHtpIcon(canvas, iconX, rowY - iconSize * 0.4f, iconSize, "pipe")
        canvas.drawText("Avoid the green", textX, rowY, htpTextPaint)
        canvas.drawText("pipes — don't crash!", textX, rowY + 44f, htpTextPaint)
        rowY += lineH + 44f

        // 3. Score
        drawHtpIcon(canvas, iconX, rowY - iconSize * 0.4f, iconSize, "star")
        canvas.drawText("Pass through pipes", textX, rowY, htpTextPaint)
        canvas.drawText("to earn points", textX, rowY + 44f, htpTextPaint)
        rowY += lineH + 44f

        // 4. Medal
        drawHtpIcon(canvas, iconX, rowY - iconSize * 0.4f, iconSize, "medal")
        canvas.drawText("Score 5+ to earn", textX, rowY, htpTextPaint)
        canvas.drawText("Bronze, Silver, Gold!", textX, rowY + 44f, htpTextPaint)

        // Tombol PLAY
        val btnW = cw * 0.6f; val btnTop = htpCardRect.bottom - 110f
        htpBtnRect.set(cx - btnW/2f, btnTop, cx + btnW/2f, btnTop + 72f)
        htpStartBtnRect.set(htpBtnRect)
        htpBtnPaint.color = Color.rgb(235, 110, 45)
        canvas.drawRoundRect(htpBtnRect, 14f, 14f, htpBtnPaint)
        canvas.drawRoundRect(htpBtnRect, 14f, 14f, cardBorderPaint)
        btnTextPaint.textSize = screenWidth * 0.065f
        canvas.drawText("LET'S PLAY!", cx, btnTop + 50f, btnTextPaint)
    }

    private fun drawHtpIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, type: String) {
        when (type) {
            "tap" -> {
                // Lingkaran jari
                htpIconPaint.color = Color.rgb(235, 110, 45)
                canvas.drawCircle(cx, cy + size * 0.5f, size * 0.55f, htpIconPaint)
                htpIconPaint.color = Color.WHITE
                canvas.drawCircle(cx, cy + size * 0.5f, size * 0.3f, htpIconPaint)
            }
            "pipe" -> {
                // Mini pipa
                val pw = size * 0.7f
                htpGreenPaint.color = Color.rgb(100, 180, 40)
                canvas.drawRect(cx - pw/2f, cy - size, cx + pw/2f, cy, htpGreenPaint)
                canvas.drawRect(cx - pw/2f - 6f, cy - size * 0.3f, cx + pw/2f + 6f, cy, htpGreenPaint)
                canvas.drawRect(cx - pw/2f, cy + size * 0.4f, cx + pw/2f, cy + size * 1.5f, htpGreenPaint)
                canvas.drawRect(cx - pw/2f - 6f, cy + size * 0.4f, cx + pw/2f + 6f, cy + size * 0.8f, htpGreenPaint)
            }
            "star" -> {
                // Bintang sederhana (lingkaran kuning + teks skor)
                htpIconPaint.color = Color.rgb(255, 200, 0)
                canvas.drawCircle(cx, cy + size * 0.3f, size * 0.6f, htpIconPaint)
                htpIconPaint.color = Color.WHITE
                val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textAlign = Paint.Align.CENTER
                    textSize = size * 0.7f; isFakeBoldText = true }
                canvas.drawText("+1", cx, cy + size * 0.65f, sp)
            }
            "medal" -> {
                // Medal emas
                htpIconPaint.color = Color.rgb(255, 215, 0)
                canvas.drawCircle(cx, cy + size * 0.4f, size * 0.6f, htpIconPaint)
                htpIconPaint.color = Color.rgb(200, 160, 0)
                canvas.drawCircle(cx, cy + size * 0.4f, size * 0.4f, htpIconPaint)
            }
        }
    }

    private fun drawGameOverUI(canvas: Canvas) {
        val cx = screenWidth*0.5f; val cy = screenHeight*0.42f
        val cw = screenWidth*0.82f; val ch = screenHeight*0.32f
        cardRect.set(cx-cw/2f, cy-ch/2f, cx+cw/2f, cy+ch/2f)
        titlePaint.textSize = screenWidth*0.11f
        canvas.drawText("GAME OVER", cx, cardRect.top-35f, titlePaint)
        canvas.drawRoundRect(cardRect, 24f, 24f, cardPaint)
        canvas.drawRoundRect(cardRect, 24f, 24f, cardBorderPaint)
        val lx = cardRect.left+45f; val rx = cardRect.right-45f
        labelPaint.textSize = 34f; numPaint.textSize = 50f
        canvas.drawText("SCORE", lx, cardRect.top+80f, labelPaint)
        canvas.drawText("$score", rx, cardRect.top+85f, numPaint)
        canvas.drawLine(lx, cardRect.top+115f, rx, cardRect.top+115f, dividerPaint)
        canvas.drawText("BEST", lx, cardRect.top+175f, labelPaint)
        canvas.drawText("$bestScore", rx, cardRect.top+180f, numPaint)
        drawMedal(canvas, cardRect.left+100f, cardRect.top+125f)
        val bw = cw*0.65f; val bt = cardRect.bottom+40f
        btnRect.set(cx-bw/2f, bt, cx+bw/2f, bt+80f); restartBtnRect.set(btnRect)
        btnTextPaint.textSize = screenWidth*0.075f
        canvas.drawRoundRect(btnRect, 16f, 16f, btnPaint)
        canvas.drawRoundRect(btnRect, 16f, 16f, cardBorderPaint)
        canvas.drawText("PLAY AGAIN", cx, bt+54f, btnTextPaint)
    }

    private fun drawMedal(canvas: Canvas, cx: Float, cy: Float) {
        medalPaint.color = when {
            score >= 30 -> Color.rgb(229,228,226)
            score >= 20 -> Color.rgb(255,215,0)
            score >= 10 -> Color.rgb(192,192,192)
            score >= 5  -> Color.rgb(205,127,50)
            else        -> return
        }
        canvas.drawCircle(cx, cy, 34f, medalPaint)
        canvas.drawCircle(cx, cy, 34f, medalBorder)
        canvas.drawCircle(cx, cy, 24f, medalBorder)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) {
            when (gameState) {
                GameState.READY -> {
                    if (howToPlayBtnRect.contains(e.x, e.y)) {
                        gameState = GameState.HOW_TO_PLAY
                    } else {
                        gameState = GameState.PLAYING; bird?.jump(); soundManager.playFlap()
                    }
                }
                GameState.HOW_TO_PLAY -> {
                    if (htpStartBtnRect.contains(e.x, e.y)) {
                        gameState = GameState.PLAYING; bird?.jump(); soundManager.playFlap()
                    }
                    // Tap di luar card → kembali ke READY
                    else if (!htpCardRect.contains(e.x, e.y)) {
                        gameState = GameState.READY
                    }
                }
                GameState.PLAYING -> { bird?.jump(); soundManager.playFlap() }
                GameState.GAME_OVER -> {
                    if (System.currentTimeMillis() - gameOverTime > 500) {
                        resetGame(fullReset = false); gameState = GameState.READY
                    }
                }
            }
        }
        return true
    }
}
