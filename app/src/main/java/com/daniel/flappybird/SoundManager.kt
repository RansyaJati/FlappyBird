package com.daniel.flappybird

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.sin

class SoundManager {

    private val sampleRate = 22050

    private val flapBuffer:  ShortArray = generateTone(400f, 750f,  80,  "sine")
    private val pointBuffer: ShortArray = generateTone(700f, 1050f, 100, "sine")
    private val hitBuffer:   ShortArray = generateTone(300f, 100f,  180, "square")
    private val dieBuffer:   ShortArray = generateTone(250f, 70f,   300, "square")

    private fun generateTone(startFreq: Float, endFreq: Float, durationMs: Int, waveform: String): ShortArray {
        val n = (sampleRate * (durationMs / 1000f)).toInt()
        val buf = ShortArray(n)
        for (i in 0 until n) {
            val p = i.toFloat() / n
            val freq = startFreq + (endFreq - startFreq) * p
            val angle = 2.0 * Math.PI * freq * i / sampleRate
            val decay = 1.0 - p * 0.6
            val s = if (waveform == "square") (if (sin(angle) >= 0) 0.5 else -0.5) * decay
                    else sin(angle) * decay
            buf[i] = (s * Short.MAX_VALUE * 0.6).toInt().toShort()
        }
        return buf
    }

    private fun playBuffer(buf: ShortArray) {
        Thread {
            try {
                val minBuf = AudioTrack.getMinBufferSize(sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val track = AudioTrack(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                    maxOf(buf.size * 2, minBuf), AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                track.write(buf, 0, buf.size)
                track.play()
                Thread.sleep((buf.size * 1000L / sampleRate) + 30L)
                track.stop(); track.release()
            } catch (_: Exception) {}
        }.also { it.isDaemon = true; it.start() }
    }

    fun playFlap()  = playBuffer(flapBuffer)
    fun playPoint() = playBuffer(pointBuffer)
    fun playHit()   = playBuffer(hitBuffer)
    fun playDie()   = playBuffer(dieBuffer)
}
