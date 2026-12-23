package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin

class SoundEngine(initialEnabled: Boolean = true) {
    @Volatile
    var enabled: Boolean = initialEnabled

    @Volatile
    private var released: Boolean = false

    private val executor = ThreadPoolExecutor(
        1,
        2,
        15L,
        TimeUnit.SECONDS,
        ArrayBlockingQueue(4),
        ThreadPoolExecutor.DiscardOldestPolicy()
    )
    private val sampleRate = 22050
    private val pcmCache = ConcurrentHashMap<String, ShortArray>()
    @Volatile
    private var lastCoinMs = 0L

    fun playJump(doubleJump: Boolean = false) {
        if (!enabled || released) return
        val key = if (doubleJump) "jump_double" else "jump"
        playCached(key) {
            if (doubleJump) synthesizeTone(420f, 980f, 0.13f, 0.24f, Wave.SQUARE)
            else synthesizeTone(280f, 660f, 0.13f, 0.24f, Wave.SQUARE)
        }
    }

    fun playCoin() {
        if (!enabled || released) return
        val now = System.currentTimeMillis()
        if (now - lastCoinMs < 60L) return
        lastCoinMs = now
        playCached("coin") { synthesizeSequence(SEQ_COIN) }
    }

    fun playBlockBump() {
        if (!enabled || released) return
        playCached("bump") { synthesizeTone(210f, 110f, 0.09f, 0.26f, Wave.TRIANGLE) }
    }

    fun playStomp() {
        if (!enabled || released) return
        playCached("stomp") { synthesizeSequence(SEQ_STOMP) }
    }

    fun playSpring() {
        if (!enabled || released) return
        playCached("spring") { synthesizeTone(240f, 920f, 0.24f, 0.26f, Wave.SINE) }
    }

    fun playFireball() {
        if (!enabled || released) return
        playCached("fireball") { synthesizeTone(680f, 220f, 0.1f, 0.2f, Wave.SAWTOOTH) }
    }

    fun playPowerUp() {
        if (!enabled || released) return
        playCached("powerup") { synthesizeSequence(SEQ_POWER_UP) }
    }

    fun playStar() {
        if (!enabled || released) return
        playCached("star") { synthesizeSequence(SEQ_STAR) }
    }

    fun playHurt() {
        if (!enabled || released) return
        playCached("hurt") { synthesizeTone(260f, 95f, 0.24f, 0.3f, Wave.SAWTOOTH) }
    }

    fun playCheckpoint() {
        if (!enabled || released) return
        playCached("checkpoint") { synthesizeSequence(SEQ_CHECKPOINT) }
    }

    fun playBossHit() {
        if (!enabled || released) return
        playCached("boss_hit") { synthesizeSequence(SEQ_BOSS_HIT) }
    }

    fun playBossRoar() {
        if (!enabled || released) return
        playCached("boss_roar") { synthesizeTone(150f, 65f, 0.36f, 0.32f, Wave.SAWTOOTH) }
    }

    fun playVictory() {
        if (!enabled || released) return
        playCached("victory") { synthesizeSequence(SEQ_VICTORY) }
    }

    fun playGameOver() {
        if (!enabled || released) return
        playCached("game_over") { synthesizeSequence(SEQ_GAME_OVER) }
    }

    fun release() {
        released = true
        pcmCache.clear()
        executor.shutdownNow()
    }

    private enum class Wave { SINE, SQUARE, TRIANGLE, SAWTOOTH }
    private data class Note(val freq: Float, val dur: Float, val amp: Float, val wave: Wave)

    private fun playCached(key: String, builder: () -> ShortArray) {
        if (released || executor.isShutdown) return
        try {
            executor.execute {
                if (released) return@execute
                try {
                    val samples = pcmCache.getOrPut(key, builder)
                    writeBuffer(samples)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                } catch (_: Throwable) {
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun synthesizeTone(
        startFreq: Float,
        endFreq: Float,
        durationSec: Float,
        amp: Float,
        wave: Wave
    ): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startFreq + (endFreq - startFreq) * t
            val env = (1f - t * 0.85f).coerceAtLeast(0f)
            phase += 2.0 * PI * freq / sampleRate
            val s = sampleWave(phase, wave)
            samples[i] = (s * env * amp * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return samples
    }

    private fun synthesizeSequence(notes: Array<Note>): ShortArray {
        var totalCount = 0
        for (n in notes) {
            totalCount += (sampleRate * n.dur).toInt().coerceAtLeast(1)
        }
        val samples = ShortArray(totalCount)
        var offset = 0
        var phase = 0.0
        for (n in notes) {
            val count = (sampleRate * n.dur).toInt().coerceAtLeast(1)
            for (i in 0 until count) {
                val t = i.toFloat() / count
                val env = if (t < 0.08f) t / 0.08f else (1f - (t - 0.08f) / 0.92f).coerceAtLeast(0f)
                phase += 2.0 * PI * n.freq / sampleRate
                val s = sampleWave(phase, n.wave)
                samples[offset + i] =
                    (s * env * n.amp * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            offset += count
        }
        return samples
    }

    private fun sampleWave(phase: Double, wave: Wave): Float {
        val norm = (phase / (2.0 * PI)) % 1.0
        val p = if (norm < 0.0) norm + 1.0 else norm
        return when (wave) {
            Wave.SINE -> sin(phase).toFloat()
            Wave.SQUARE -> if (p < 0.5) 0.72f else -0.72f
            Wave.TRIANGLE -> (if (p < 0.5) p * 4.0 - 1.0 else 3.0 - p * 4.0).toFloat()
            Wave.SAWTOOTH -> (p * 2.0 - 1.0).toFloat()
        }
    }

    private fun writeBuffer(samples: ShortArray) {
        if (released) return
        val reportedMin = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (reportedMin <= 0) return
        val bufSize = reportedMin.coerceAtLeast(samples.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            val written = track.write(samples, 0, samples.size)
            if (written <= 0 || released) return
            track.play()
            val sleepMs = (samples.size * 1000L / sampleRate) + 40L
            Thread.sleep(sleepMs)
        } finally {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
            } catch (_: IllegalStateException) {
            }
            track.release()
        }
    }

    companion object {
        private val SEQ_COIN = arrayOf(
            Note(988f, 0.055f, 0.22f, Wave.SQUARE),
            Note(1319f, 0.16f, 0.24f, Wave.SQUARE)
        )
        private val SEQ_STOMP = arrayOf(
            Note(340f, 0.045f, 0.28f, Wave.SQUARE),
            Note(620f, 0.07f, 0.25f, Wave.SQUARE)
        )
        private val SEQ_POWER_UP = arrayOf(
            Note(523f, 0.06f, 0.24f, Wave.SQUARE),
            Note(659f, 0.06f, 0.24f, Wave.SQUARE),
            Note(784f, 0.06f, 0.24f, Wave.SQUARE),
            Note(1046f, 0.18f, 0.26f, Wave.SQUARE)
        )
        private val SEQ_STAR = arrayOf(
            Note(659f, 0.07f, 0.25f, Wave.SQUARE),
            Note(880f, 0.07f, 0.25f, Wave.SQUARE),
            Note(1046f, 0.07f, 0.25f, Wave.SQUARE),
            Note(1319f, 0.24f, 0.28f, Wave.SQUARE)
        )
        private val SEQ_CHECKPOINT = arrayOf(
            Note(587f, 0.08f, 0.22f, Wave.TRIANGLE),
            Note(880f, 0.18f, 0.25f, Wave.TRIANGLE)
        )
        private val SEQ_BOSS_HIT = arrayOf(
            Note(190f, 0.08f, 0.32f, Wave.SAWTOOTH),
            Note(120f, 0.12f, 0.32f, Wave.SQUARE),
            Note(520f, 0.1f, 0.24f, Wave.SQUARE)
        )
        private val SEQ_VICTORY = arrayOf(
            Note(523f, 0.09f, 0.24f, Wave.SQUARE),
            Note(659f, 0.09f, 0.24f, Wave.SQUARE),
            Note(784f, 0.09f, 0.24f, Wave.SQUARE),
            Note(1046f, 0.12f, 0.26f, Wave.SQUARE),
            Note(784f, 0.08f, 0.22f, Wave.SQUARE),
            Note(1046f, 0.34f, 0.28f, Wave.SQUARE)
        )
        private val SEQ_GAME_OVER = arrayOf(
            Note(392f, 0.14f, 0.26f, Wave.TRIANGLE),
            Note(330f, 0.14f, 0.26f, Wave.TRIANGLE),
            Note(262f, 0.16f, 0.26f, Wave.TRIANGLE),
            Note(196f, 0.35f, 0.28f, Wave.SAWTOOTH)
        )
    }
}
