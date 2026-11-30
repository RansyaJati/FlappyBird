package com.daniel.flappybird

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.sin

class Bird(var x: Float, var y: Float, val radius: Float = 26f) {

    var velocity: Float = 0f
    private val gravity      = 2800f
    private val jumpStrength = -900f
    private val maxFallSpeed = 1400f

    var rotation: Float = 0f
    private var wingCycle = 0f

    private val bodyPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(247, 182, 39) }
    private val bellyPaint  = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(242, 224, 150) }
    private val wingPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 230, 80) }
    private val beakPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(240, 90, 40) }
    private val eyePaint    = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val pupilPaint  = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 30, 10); style = Paint.Style.STROKE; strokeWidth = 3.5f }

    private val bodyRect  = RectF()
    private val bellyRect = RectF()
    private val wingRect  = RectF()
    private val beakPath  = Path()

    fun jump() { velocity = jumpStrength }

    fun update(dt: Float) {
        velocity = (velocity + gravity * dt).coerceAtMost(maxFallSpeed)
        y += velocity * dt
        val targetRot = if (velocity < 0) -25f else ((velocity / maxFallSpeed) * 90f).coerceAtMost(80f)
        rotation += (targetRot - rotation) * 0.25f
        wingCycle += 18f * dt
    }

    fun updateDead(dt: Float) {
        velocity = (velocity + gravity * 1.4f * dt).coerceAtMost(maxFallSpeed)
        y += velocity * dt
        rotation = (rotation + 400f * dt).coerceAtMost(90f)
    }

    fun hoverUpdate(frame: Float) {
        y += sin(frame * 0.08f) * 1.5f
        velocity = 0f; rotation = 0f
        wingCycle += 0.15f
    }

    fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotation)

        bodyRect.set(-radius * 1.15f, -radius * 0.95f, radius * 1.15f, radius * 0.95f)
        canvas.drawOval(bodyRect, bodyPaint)
        canvas.drawOval(bodyRect, strokePaint)

        bellyRect.set(-radius * 0.7f, 0f, radius * 0.7f, radius * 0.85f)
        canvas.drawOval(bellyRect, bellyPaint)

        beakPath.rewind()
        beakPath.moveTo(radius * 0.85f, -radius * 0.2f)
        beakPath.lineTo(radius * 1.6f,   radius * 0.1f)
        beakPath.lineTo(radius * 0.85f,  radius * 0.45f)
        beakPath.close()
        canvas.drawPath(beakPath, beakPaint)
        canvas.drawPath(beakPath, strokePaint)

        val flapOffset = sin(wingCycle) * (radius * 0.5f)
        wingRect.set(-radius * 0.9f, -radius * 0.3f + flapOffset * 0.3f,
                     -radius * 0.1f,  radius * 0.45f - flapOffset * 0.7f)
        canvas.drawOval(wingRect, wingPaint)
        canvas.drawOval(wingRect, strokePaint)

        val eyeX = radius * 0.45f; val eyeY = -radius * 0.35f; val eyeR = radius * 0.36f
        canvas.drawCircle(eyeX, eyeY, eyeR, eyePaint)
        canvas.drawCircle(eyeX, eyeY, eyeR, strokePaint)
        val px = eyeX + eyeR * 0.35f; val pr = eyeR * 0.45f
        canvas.drawCircle(px, eyeY, pr, pupilPaint)
        canvas.drawCircle(px - 1.5f, eyeY - 1.5f, 2f, eyePaint)

        canvas.restore()
    }
}
