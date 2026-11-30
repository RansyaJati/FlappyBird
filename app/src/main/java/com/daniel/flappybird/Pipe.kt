package com.daniel.flappybird

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

class Pipe(
    var x: Float,
    val topHeight: Float,
    val gap: Float,
    val screenHeight: Float,
    val width: Float = 140f
) {
    val bottomY: Float     = topHeight + gap
    val bottomHeight: Float= screenHeight - bottomY
    var passed: Boolean    = false

    private val capHeight   = 50f
    private val capOverhang = 8f

    private val pipePaint      = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(115, 191, 46) }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(149, 226, 73) }
    private val shadowPaint    = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(85, 148, 30) }
    private val borderPaint    = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 60, 20); style = Paint.Style.STROKE; strokeWidth = 5f }

    private val rect = RectF()

    fun update(move: Float) { x -= move }

    fun draw(canvas: Canvas) {
        drawBody(canvas, x, 0f, topHeight - capHeight)
        rect.set(x - capOverhang, topHeight - capHeight, x + width + capOverhang, topHeight)
        drawCap(canvas, rect)
        rect.set(x - capOverhang, bottomY, x + width + capOverhang, bottomY + capHeight)
        drawCap(canvas, rect)
        drawBody(canvas, x, bottomY + capHeight, bottomHeight - capHeight)
    }

    private fun drawBody(canvas: Canvas, left: Float, top: Float, h: Float) {
        if (h <= 0f) return
        val r = left + width; val b = top + h
        canvas.drawRect(left, top, r, b, pipePaint)
        canvas.drawRect(left + 10f, top, left + 26f, b, highlightPaint)
        canvas.drawRect(r - 22f, top, r - 8f, b, shadowPaint)
        canvas.drawRect(left, top, r, b, borderPaint)
    }

    private fun drawCap(canvas: Canvas, r: RectF) {
        val l = r.left; val ri = r.right
        canvas.drawRoundRect(r, 6f, 6f, pipePaint)
        r.set(l + 12f, r.top, l + 28f, r.bottom); canvas.drawRect(r, highlightPaint)
        r.set(ri - 24f, r.top, ri - 10f, r.bottom); canvas.drawRect(r, shadowPaint)
        r.set(l, r.top, ri, r.bottom); canvas.drawRoundRect(r, 6f, 6f, borderPaint)
    }

    fun collidesWith(bx: Float, by: Float, br: Float): Boolean {
        return circleRect(bx, by, br, x - capOverhang, 0f, x + width + capOverhang, topHeight) ||
               circleRect(bx, by, br, x - capOverhang, bottomY, x + width + capOverhang, screenHeight)
    }

    private fun circleRect(cx: Float, cy: Float, r: Float,
                            rx1: Float, ry1: Float, rx2: Float, ry2: Float): Boolean {
        val nx = cx.coerceIn(rx1, rx2); val ny = cy.coerceIn(ry1, ry2)
        val dx = cx - nx; val dy = cy - ny
        return dx * dx + dy * dy < r * r
    }
}
