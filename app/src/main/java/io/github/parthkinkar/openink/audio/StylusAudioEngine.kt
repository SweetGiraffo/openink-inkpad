package io.github.parthkinkar.openink.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Click-free, strictly motion-gated writing & tactile action sound engine backed by SoundPool.
 * Uses smooth exponential volume ramping instead of hard stop()/play() cuts so pausing
 * mid-stroke fades cleanly to silence with zero clipping.
 */
class StylusAudioEngine(context: Context) {

    companion object {
        private const val MIN_MOVE_VELOCITY = 0.04f // px/ms
        private const val IDLE_FADE_MS = 45L
        private const val RAMP_TICK_MS = 16L
    }

    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) stopNibLoop()
        }

    var volumePercent: Int = 140
        set(value) {
            field = value.coerceIn(0, 300)
            if (field == 0) stopNibLoop()
        }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentVol = 0f
    private var targetVol = 0f

    private val idleFadeRunnable = Runnable { fadeToSilence() }
    private val rampRunnable = object : Runnable {
        override fun run() {
            if (activeStreamId == 0) return
            currentVol += (targetVol - currentVol) * 0.42f
            if (targetVol == 0f && currentVol < 0.01f) {
                // A muted infinite stream still uses the audio mixer.
                stopNibLoop()
                return
            }
            soundPool.setVolume(activeStreamId, currentVol, currentVol)
            if (abs(targetVol - currentVol) > 0.008f) {
                mainHandler.postDelayed(this, RAMP_TICK_MS)
            }
        }
    }

    private val soundPool: SoundPool
    private val sampleRate = 22050
    private var paperLoopId = 0
    private var tapSoundId = 0
    private var activeStreamId = 0

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build()
        val dir = File(context.cacheDir, "inkpad_audio").apply { mkdirs() }
        paperLoopId = loadSynth(dir, "nib_paper.wav", sampleRate) { synthPaperLoop(0.12) }
        tapSoundId = loadSynth(dir, "ui_tap.wav", (sampleRate * 0.036).toInt()) { synthTap(560.0, 0.036, 95.0) }
    }

    private fun effectiveVol(base: Float): Float {
        if (!enabled || volumePercent <= 0) return 0f
        return (base * (volumePercent / 100f)).coerceIn(0f, 1.0f)
    }

    fun updateMotion(velocityPxPerMs: Float, pressure: Float) {
        if (!enabled || volumePercent <= 0 || velocityPxPerMs < MIN_MOVE_VELOCITY) {
            fadeToSilence()
            return
        }
        if (paperLoopId == 0) return
        mainHandler.removeCallbacks(idleFadeRunnable)
        mainHandler.postDelayed(idleFadeRunnable, IDLE_FADE_MS)

        val p = pressure.coerceIn(0.2f, 1.0f)
        val v = ((velocityPxPerMs - MIN_MOVE_VELOCITY) / 1.4f).coerceIn(0f, 1f)
        val raw = (v * v * 0.4f + v * 0.6f) * (0.6f + p * 0.4f)
        targetVol = effectiveVol(raw)
        val rate = (0.88f + v * 0.30f).coerceIn(0.78f, 1.30f)

        if (activeStreamId == 0) {
            currentVol = targetVol * 0.35f
            activeStreamId = soundPool.play(paperLoopId, currentVol, currentVol, 1, -1, rate)
        } else {
            soundPool.setRate(activeStreamId, rate)
        }
        mainHandler.removeCallbacks(rampRunnable)
        mainHandler.post(rampRunnable)
    }

    fun fadeToSilence() {
        mainHandler.removeCallbacks(idleFadeRunnable)
        targetVol = 0f
        if (activeStreamId != 0) {
            mainHandler.removeCallbacks(rampRunnable)
            mainHandler.post(rampRunnable)
        }
    }

    fun stopNibLoop() {
        mainHandler.removeCallbacks(idleFadeRunnable)
        mainHandler.removeCallbacks(rampRunnable)
        currentVol = 0f
        targetVol = 0f
        if (activeStreamId != 0) {
            soundPool.setVolume(activeStreamId, 0f, 0f)
            soundPool.stop(activeStreamId)
            activeStreamId = 0
        }
    }

    fun playTap() {
        if (!enabled || volumePercent <= 0 || tapSoundId == 0) return
        val v = effectiveVol(0.48f)
        soundPool.play(tapSoundId, v, v, 0, 0, 1.0f)
    }

    fun release() {
        stopNibLoop()
        soundPool.release()
    }

    private fun loadSynth(dir: File, name: String, samples: Int, synth: () -> ShortArray): Int {
        val file = File(dir, name)
        if (file.length() != 44L + samples * 2L) writeWav(file, synth(), sampleRate)
        return soundPool.load(file.absolutePath, 1)
    }

    private fun synthPaperLoop(cutoff: Double): ShortArray {
        val n = sampleRate
        val buf = DoubleArray(n)
        var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
        var lp1 = 0.0; var lp2 = 0.0
        var dcPrev = 0.0; var dcOut = 0.0
        var peak = 1e-6
        val rng = Random(73)
        for (i in 0 until n) {
            val w = rng.nextDouble(-1.0, 1.0)
            b0 = 0.997 * b0 + w * 0.029
            b1 = 0.985 * b1 + w * 0.032
            b2 = 0.950 * b2 + w * 0.048
            val pink = b0 + b1 + b2 + w * 0.035
            lp1 += cutoff * (pink - lp1)
            lp2 += cutoff * (lp1 - lp2)
            dcOut = lp2 - dcPrev + 0.992 * dcOut
            dcPrev = lp2
            val margin = 512
            val env = when {
                i < margin -> i.toDouble() / margin
                i >= n - margin -> (n - i).toDouble() / margin
                else -> 1.0
            }
            val s = dcOut * env
            buf[i] = s
            val a = abs(s)
            if (a > peak) peak = a
        }
        val norm = 0.72 / peak
        return ShortArray(n) { i -> (buf[i] * norm * 32767.0).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun synthTap(freq: Double, durSec: Double, decay: Double): ShortArray {
        val n = (sampleRate * durSec).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            (sin(2.0 * PI * freq * t) * exp(-decay * t) * 21000.0).toInt().toShort()
        }
    }

    private fun writeWav(file: File, pcm: ShortArray, rate: Int) {
        val dataSize = pcm.size * 2
        val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataSize)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(1)
        buf.putInt(rate)
        buf.putInt(rate * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataSize)
        for (s in pcm) buf.putShort(s)
        FileOutputStream(file).use { it.write(buf.array()) }
    }
}
