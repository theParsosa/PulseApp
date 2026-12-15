package com.pulse.system

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset offline audio engine inspired by pixeler/Box's soundscapes & tactile chimes:
 *  - Soft synthesized start chime, warm completion bell, and subtle pencil task-done stroke
 *  - Seamless looping brown or white noise generated into a static PCM buffer (~0% CPU while looping)
 */
class PulseAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private var ambientTrack: AudioTrack? = null
    private var currentAmbientMode: String = "off"

    fun playTaskDone() {
        scope.launch {
            playPcmOneShot(buildPencilStrokeSamples(sampleRate = 22050), sampleRate = 22050)
        }
    }

    fun playFocusStart() {
        scope.launch {
            playPcmOneShot(
                buildChimeSamples(
                    frequenciesHz = floatArrayOf(523.25f, 659.25f),
                    stepMs = 110,
                    decayMs = 300,
                    amplitude = 0.16f,
                    sampleRate = 22050,
                ),
                sampleRate = 22050,
            )
        }
    }

    fun playFocusFinish(style: String = "chime") {
        scope.launch {
            val samples = when (style) {
                "bell" -> buildChimeSamples(
                    frequenciesHz = floatArrayOf(440.0f, 880.0f, 1318.5f),
                    stepMs = 45,
                    decayMs = 950,
                    amplitude = 0.16f,
                    sampleRate = 22050,
                )
                "ping" -> buildChimeSamples(
                    frequenciesHz = floatArrayOf(880.0f, 1174.66f),
                    stepMs = 130,
                    decayMs = 420,
                    amplitude = 0.17f,
                    sampleRate = 22050,
                )
                else -> buildChimeSamples(
                    frequenciesHz = floatArrayOf(659.25f, 830.61f, 1046.50f),
                    stepMs = 150,
                    decayMs = 700,
                    amplitude = 0.18f,
                    sampleRate = 22050,
                )
            }
            playPcmOneShot(samples, sampleRate = 22050)
        }
    }

    fun startAmbient(mode: String) {
        if (mode !in SUPPORTED_AMBIENT_MODES) {
            stopAmbient()
            return
        }
        scope.launch {
            synchronized(lock) {
                if (currentAmbientMode == mode && ambientTrack != null) {
                    runCatching {
                        if (ambientTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            ambientTrack?.play()
                        }
                    }
                    return@launch
                }
                releaseAmbientLocked()
                currentAmbientMode = mode
                val sampleRate = 16000
                val samples = buildLoopableSoundscapeSamples(mode = mode, seconds = 4, sampleRate = sampleRate)
                val track = createStaticTrack(samples, sampleRate, loop = true) ?: return@launch
                ambientTrack = track
                runCatching { track.play() }
            }
        }
    }

    fun pauseAmbient() {
        synchronized(lock) {
            runCatching {
                if (ambientTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    ambientTrack?.pause()
                }
            }
        }
    }

    fun stopAmbient() {
        synchronized(lock) {
            currentAmbientMode = "off"
            releaseAmbientLocked()
        }
    }

    private fun releaseAmbientLocked() {
        ambientTrack?.let { tr ->
            runCatching { tr.stop() }
            runCatching { tr.release() }
        }
        ambientTrack = null
    }

    private fun playPcmOneShot(samples: ShortArray, sampleRate: Int) {
        val track = createStaticTrack(samples, sampleRate, loop = false) ?: return
        runCatching {
            track.play()
            val durationMs = (samples.size * 1000L / sampleRate) + 80L
            Thread.sleep(durationMs)
            track.stop()
        }
        runCatching { track.release() }
    }

    private fun createStaticTrack(samples: ShortArray, sampleRate: Int, loop: Boolean): AudioTrack? =
        runCatching {
            val bytes = samples.size * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bytes)
                .build()
            track.write(samples, 0, samples.size)
            if (loop) {
                track.setLoopPoints(0, samples.size, -1)
            }
            track
        }.getOrNull()

    private fun buildChimeSamples(
        frequenciesHz: FloatArray,
        stepMs: Int,
        decayMs: Int,
        amplitude: Float,
        sampleRate: Int,
    ): ShortArray {
        val totalMs = (frequenciesHz.size - 1) * stepMs + decayMs
        val count = (sampleRate * totalMs) / 1000
        val out = ShortArray(count)
        val mix = FloatArray(count)

        frequenciesHz.forEachIndexed { idx, freq ->
            val startIdx = (idx * stepMs * sampleRate) / 1000
            val len = (decayMs * sampleRate) / 1000
            val attack = (0.02f * sampleRate).coerceAtLeast(1f)
            for (j in 0 until len) {
                val pos = startIdx + j
                if (pos >= count) break
                val t = j.toFloat() / sampleRate
                val env = if (j < attack) {
                    j / attack
                } else {
                    val norm = (j - attack) / (len - attack).coerceAtLeast(1f)
                    (1f - norm).pow(2.4f)
                }
                mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * amplitude
            }
        }

        for (i in 0 until count) {
            out[i] = (mix[i].coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun buildPencilStrokeSamples(sampleRate: Int): ShortArray {
        val count = (sampleRate * 0.16f).toInt()
        val out = ShortArray(count)
        val rng = Random(42)
        var lastHp = 0f
        var prevNoise = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val p = (t / 0.16f).coerceIn(0f, 1f)
            val env = sin(p.pow(0.75f) * PI).toFloat() * (0.88f + 0.12f * sin(t * 1400f))
            val raw = rng.nextFloat() * 2f - 1f
            // Simple 1-pole high-pass + body thump for crisp paper stroke feel
            lastHp = 0.65f * (lastHp + raw - prevNoise)
            prevNoise = raw
            val thump = if (t < 0.04f) sin(2.0 * PI * 160.0 * t).toFloat() * (1f - t / 0.04f) * 0.12f else 0f
            val sample = (lastHp * 0.18f * env + thump).coerceIn(-0.95f, 0.95f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun buildLoopableSoundscapeSamples(mode: String, seconds: Int, sampleRate: Int): ShortArray {
        val count = sampleRate * seconds
        val buf = FloatArray(count)
        val rng = Random(mode.hashCode())
        var brownState = 0f
        var lpState = 0f
        var windFilter = 0f
        var rainDropEnv = 0f

        for (i in 0 until count) {
            val white = rng.nextFloat() * 2f - 1f
            when (mode) {
                "brown" -> {
                    brownState = ((brownState + 0.028f * white) / 1.028f).coerceIn(-1f, 1f)
                    buf[i] = brownState * 0.55f
                }
                "rain" -> {
                    // Warm rain bed + soft occasional droplet patters
                    lpState += 0.18f * (white - lpState)
                    brownState = ((brownState + 0.018f * white) / 1.018f).coerceIn(-1f, 1f)
                    if (rng.nextFloat() < 0.0014f) {
                        rainDropEnv = 0.28f + rng.nextFloat() * 0.18f
                    }
                    rainDropEnv *= 0.988f
                    val drop = (rng.nextFloat() * 2f - 1f) * rainDropEnv
                    buf[i] = (brownState * 0.34f + lpState * 0.11f + drop * 0.16f)
                }
                "wind" -> {
                    // Slow sinusoidal wind swell sweeping softly filtered air
                    val t = i.toFloat() / sampleRate
                    val swell = 0.55f + 0.45f * sin(2.0 * PI * (1.0 / seconds) * t).toFloat()
                    val gust = 0.72f + 0.28f * sin(2.0 * PI * (2.0 / seconds) * t + 1.1).toFloat()
                    lpState += (0.045f + 0.07f * swell) * (white - lpState)
                    windFilter += 0.12f * (lpState - windFilter)
                    buf[i] = windFilter * (0.28f + 0.26f * swell * gust)
                }
                else -> {
                    // Soft warm white noise (filtered slightly so it is easy on ears)
                    lpState += 0.25f * (white - lpState)
                    buf[i] = lpState * 0.16f
                }
            }
        }

        // Crossfade last 150ms back into first 150ms so loop wrap is click-free
        val fadeLen = (sampleRate * 0.15f).toInt().coerceAtMost(count / 4)
        for (i in 0 until fadeLen) {
            val w = i.toFloat() / fadeLen
            val tailIdx = count - fadeLen + i
            buf[i] = buf[i] * w + buf[tailIdx] * (1f - w)
        }
        val loopCount = count - fadeLen
        return ShortArray(loopCount) { idx ->
            (buf[idx].coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        private val SUPPORTED_AMBIENT_MODES = setOf("brown", "white", "rain", "wind")
    }
}
