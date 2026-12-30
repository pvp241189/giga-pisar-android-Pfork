package ru.gigapisar.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent

/**
 * Pauses whatever is playing while a dictation runs, and starts it again afterwards
 * only when this class is the one that paused it.
 */
class MediaPauser(
    context: Context,
) {
    private val audio = context.applicationContext.getSystemService(AudioManager::class.java)
    private var holding = false
    private var pausedByUs = false
    private var focusRequest: AudioFocusRequest? = null

    fun start(enabled: Boolean) {
        if (!enabled || holding) return
        holding = true
        pausedByUs = false
        val manager = audio ?: return
        val wasPlaying = manager.isMusicActive
        requestFocus(manager)
        if (wasPlaying && manager.isMusicActive) {
            dispatch(manager, KeyEvent.KEYCODE_MEDIA_PAUSE)
            pausedByUs = true
        } else if (wasPlaying) {
            pausedByUs = true
        }
    }

    fun stop() {
        if (!holding) return
        holding = false
        val manager = audio
        if (manager != null) {
            abandonFocus(manager)
            if (pausedByUs && !manager.isMusicActive) {
                dispatch(manager, KeyEvent.KEYCODE_MEDIA_PLAY)
            }
        }
        pausedByUs = false
    }

    private fun requestFocus(manager: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request =
                AudioFocusRequest
                    .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    ).setOnAudioFocusChangeListener { }
                    .build()
            focusRequest = request
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    private fun abandonFocus(manager: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { manager.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(null)
        }
    }

    private fun dispatch(
        manager: AudioManager,
        key: Int,
    ) {
        manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }
}
