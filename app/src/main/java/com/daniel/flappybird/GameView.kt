package com.daniel.flappybird

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView

class GameView(context: Context) : SurfaceView(context),
    SurfaceHolder.Callback, Choreographer.FrameCallback {

    // --- Konstanta game ---
    private val GRAVITY      = 2000f   // px/s²
    private val JUMP         = -750f   // px/s
    private val PIPE_SPEED   = 350f    // px/s
    private val PIPE_GAP     = 420f    // jarak antar pipa atas & bawah
    private val PIPE_INTERVAL= 500f    // jarak antar pasangan pipa (px)
    private val PIPE_WIDTH   = 120f

    // --- State ---
    private enum class State { READY, PLAYING, DEAD }
    private var state = State.READY
    private var score = 0
    private var best  = context.getSharedPreferences("fb", Context.MODE_PRIVATE)
                            .getInt("best", 0)
    private val prefs = context.getSharedPreferences("fb", Context.MODE_PRIVATE)

    // --- Burung ---
    private var bx = 0f; private var by = 0f
    private var bv = 0f                     // velocity vertikal
    private val br = 28f                    // radius

    // --- Pipa (maks 4 pasang di layar) ---
    private val pipeX    = FloatArray(4)
    private val pipeTopH = FloatArray(4)    // tinggi pipa atas
    private var pipeHead = 0                // indeks pipa paling kanan berikutnya

    // --- Waktu ---
    private var lastNs = 0L
    @Volatile private var running = false

    // --- Paint (dibuat sekali) ---
    private val bgPaint   = Paint().apply { color = Color.rgb(78, 192, 202) }
    private val groundPaint= Paint().apply { color = Color.rgb(115, 191, 46) }
    private val pipePaint = Paint().apply { color = Color.rgb(100, 180, 40) }
    private val pipeDarkPaint= Paint().apply { color = Color.rgb(70, 140, 20) }
    private val birdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 220, 50) }
    private val birdEye   = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER
        textSize = 80f; isFakeBoldText = true
    }
    private val subPaint  = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER
        textSize = 36f; isFakeBoldText = true
    }

    private var W = 0f; private var H = 0f
    private val GROUND = 100f   // tinggi tanah (px)

    init { holder.addCallback(this); isFocusable = true }

    // =========================================================
    // Surface
    // =========================================================
    override fun surfaceCreated(holder: SurfaceHolder) {
        W = width.toFloat(); H = height.toFloat()
        reset()
        running = true
        lastNs  = System.nanoTime()
        Choreographer.getInstance().postFrameCallback(this)
    }
    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) {
        W = w.toFloat(); H = hh.toFloat()
    }
    override fun surfaceDestroyed(holder: SurfaceHolder) { running = false }

    fun pause()  { running = false; Choreographer.getInstance().removeFrameCallback(this) }
    fun resume() {
        if (!running) {
            running = true; lastNs = System.nanoTime()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    // =========================================================
    // Reset
    // =========================================================
    private fun reset() {
        bx = W * 0.25f; by = H * 0.45f; bv = 0f
        score = 0
        // Inisialisasi pipa di luar layar kanan
        for (i in 0..3) {
            pipeX[i]    = W + PIPE_WIDTH + i * PIPE_INTERVAL
            pipeTopH[i] = randomTopH()
        }
        pipeHead = 0
    }

    private fun randomTopH(): Float {
        val min = H * 0.15f
        val max = H - GROUND - PIPE_GAP - H * 0.15f
        return min + Math.random().toFloat() * (max - min)
    }

    // =========================================================
    // Frame loop (Choreographer — VSync)
    // =========================================================
    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        val dt = ((frameTimeNanos - lastNs) / 1e9f).coerceIn(0f, 0.05f)
        lastNs = frameTimeNanos
        update(dt)
        draw()
        Choreographer.getInstance().postFrameCallback(this)
    }

    // =========================================================
    // Update
    // =========================================================
    private fun update(dt: Float) {
        if (state != State.PLAYING) return

        // Burung
        bv += GRAVITY * dt
        by += bv * dt

        // Mati: kena tanah atau langit-langit
        if (by + br >= H - GROUND || by - br <= 0f) { die(); return }

        // Pipa
        for (i in 0..3) {
            pipeX[i] -= PIPE_SPEED * dt

            // Recycling pipa yang sudah keluar kiri layar
            if (pipeX[i] + PIPE_WIDTH < 0f) {
                // Taruh di belakang pipa yang paling kanan
                val maxX = pipeX.max()
                pipeX[i]    = maxX + PIPE_INTERVAL
                pipeTopH[i] = randomTopH()
            }

            // Tabrakan
            val px1 = pipeX[i]; val px2 = px1 + PIPE_WIDTH
            val topH= pipeTopH[i]; val botY = topH + PIPE_GAP
            if (bx + br > px1 && bx - br < px2) {
                if (by - br < topH || by + br > botY) { die(); return }
            }

            // Skor: burung melewati pipa
            if (!pipePassed[i] && bx - br > px2) {
                pipePassed[i] = true
                score++
                if (score > best) { best = score; prefs.edit().putInt("best", best).apply() }
            }
        }
    }

    private val pipePassed = BooleanArray(4)

    private fun die() {
        state = State.DEAD
    }

    // =========================================================
    // Draw
    // =========================================================
    private fun draw() {
        val canvas: Canvas = holder.lockCanvas() ?: return
        try {
            // Background
            canvas.drawColor(Color.rgb(78, 192, 202))

            // Pipa
            for (i in 0..3) {
                val px = pipeX[i]; val th = pipeTopH[i]; val by2 = th + PIPE_GAP
                // pipa atas
                canvas.drawRect(px, 0f, px + PIPE_WIDTH, th, pipePaint)
                canvas.drawRect(px - 8f, th - 40f, px + PIPE_WIDTH + 8f, th, pipeDarkPaint)
                // pipa bawah
                canvas.drawRect(px, by2, px + PIPE_WIDTH, H - GROUND, pipePaint)
                canvas.drawRect(px - 8f, by2, px + PIPE_WIDTH + 8f, by2 + 40f, pipeDarkPaint)
            }

            // Tanah
            canvas.drawRect(0f, H - GROUND, W, H, groundPaint)

            // Burung (lingkaran sederhana)
            canvas.drawCircle(bx, by, br, birdPaint)
            canvas.drawCircle(bx + br * 0.4f, by - br * 0.2f, br * 0.22f, birdEye)

            // UI
            when (state) {
                State.READY -> {
                    canvas.drawText("FLAPPY BIRD", W / 2f, H * 0.3f, textPaint)
                    canvas.drawText("Tap to start", W / 2f, H * 0.3f + 60f, subPaint)
                    canvas.drawText("Best: $best", W / 2f, H * 0.3f + 110f, subPaint)
                }
                State.PLAYING -> {
                    canvas.drawText("$score", W / 2f, 130f, textPaint)
                }
                State.DEAD -> {
                    canvas.drawText("$score", W / 2f, H * 0.35f, textPaint)
                    subPaint.textSize = 44f
                    canvas.drawText("GAME OVER", W / 2f, H * 0.35f - 90f, subPaint)
                    subPaint.textSize = 36f
                    canvas.drawText("Best: $best", W / 2f, H * 0.35f + 60f, subPaint)
                    canvas.drawText("Tap to retry", W / 2f, H * 0.35f + 110f, subPaint)
                }
            }
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    // =========================================================
    // Touch
    // =========================================================
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) {
            when (state) {
                State.READY -> { state = State.PLAYING; bv = JUMP }
                State.PLAYING -> { bv = JUMP }
                State.DEAD -> { reset(); state = State.READY }
            }
        }
        return true
    }
}
