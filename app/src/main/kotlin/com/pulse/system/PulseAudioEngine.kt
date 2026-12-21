package com.pulse.system

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.pulse.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * High-quality offline stereo audio engine (44.1 kHz AAC assets in res/raw):
 *  - Original royalty-free Tibetan singing bowl, warm major-7th chime, marimba pop & ping
 *  - Seamless 10s equal-power crossfaded stereo ambient loops (rain, wind, brown, soft white)
 */
class PulseAudioEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Any()
    private var ambientPlayer: MediaPlayer? = null
    private var activeOneShotPlayer: MediaPlayer? = null
    private var currentAmbientMode: String = "off"

    private val mediaAttrs: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    fun playTaskDone() {
        playOneShot(R.raw.sfx_task_done, volume = 0.65f)
    }

    fun playFocusStart() {
        playOneShot(R.raw.sfx_focus_start, volume = 0.72f)
    }

    fun playFocusFinish(style: String = "chime") {
        val resId = when (style) {
            "bell" -> R.raw.sfx_finish_bell
            "ping" -> R.raw.sfx_finish_ping
            else -> R.raw.sfx_finish_chime
        }
        playOneShot(resId, volume = 0.80f)
    }

    fun startAmbient(mode: String) {
        val resId = ambientResFor(mode) ?: run {
            stopAmbient()
            return
        }
        scope.launch {
            synchronized(lock) {
                if (currentAmbientMode == mode && ambientPlayer != null) {
                    runCatching {
                        if (ambientPlayer?.isPlaying == false) ambientPlayer?.start()
                    }
                    return@launch
                }
                releaseAmbientLocked()
                currentAmbientMode = mode
                val mp = createPlayer(resId, looping = true, volume = 0.55f) ?: return@launch
                ambientPlayer = mp
                runCatching { mp.start() }
            }
        }
    }

    fun pauseAmbient() {
        synchronized(lock) {
            runCatching {
                if (ambientPlayer?.isPlaying == true) ambientPlayer?.pause()
            }
        }
    }

    fun stopAmbient() {
        synchronized(lock) {
            currentAmbientMode = "off"
            releaseAmbientLocked()
        }
    }

    private fun ambientResFor(mode: String): Int? = when (mode) {
        "brown" -> R.raw.amb_brown
        "white" -> R.raw.amb_white
        "rain" -> R.raw.amb_rain
        "wind" -> R.raw.amb_wind
        else -> null
    }

    private fun playOneShot(resId: Int, volume: Float) {
        scope.launch {
            synchronized(lock) {
                activeOneShotPlayer?.let { prev ->
                    runCatching { if (prev.isPlaying) prev.stop() }
                    runCatching { prev.release() }
                }
                activeOneShotPlayer = null
                val mp = createPlayer(resId, looping = false, volume = volume) ?: return@launch
                activeOneShotPlayer = mp
                mp.setOnCompletionListener { player ->
                    synchronized(lock) {
                        if (activeOneShotPlayer === player) activeOneShotPlayer = null
                    }
                    runCatching { player.release() }
                }
                mp.setOnErrorListener { player, _, _ ->
                    synchronized(lock) {
                        if (activeOneShotPlayer === player) activeOneShotPlayer = null
                    }
                    runCatching { player.release() }
                    true
                }
                runCatching { mp.start() }.onFailure {
                    synchronized(lock) {
                        if (activeOneShotPlayer === mp) activeOneShotPlayer = null
                    }
                    runCatching { mp.release() }
                }
            }
        }
    }

    private fun createPlayer(resId: Int, looping: Boolean, volume: Float): MediaPlayer? = runCatching {
        MediaPlayer.create(context.applicationContext, resId)?.apply {
            setAudioAttributes(mediaAttrs)
            isLooping = looping
            setVolume(volume, volume)
        }
    }.getOrNull()

    private fun releaseAmbientLocked() {
        ambientPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        ambientPlayer = null
    }

    companion object {
        val SUPPORTED_AMBIENT_MODES = setOf("brown", "white", "rain", "wind")
    }
}
