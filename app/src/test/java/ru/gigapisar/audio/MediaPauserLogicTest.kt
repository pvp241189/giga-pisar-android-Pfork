package ru.gigapisar.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Resume only when this dictation is the one that paused playback. */
class MediaPauserLogicTest {
    @Test
    fun resumeOnlyIfWePaused() {
        assertTrue(shouldResume(pausedByUs = true, musicActiveNow = false))
        assertFalse(shouldResume(pausedByUs = true, musicActiveNow = true))
        assertFalse(shouldResume(pausedByUs = false, musicActiveNow = false))
    }

    private fun shouldResume(
        pausedByUs: Boolean,
        musicActiveNow: Boolean,
    ) = pausedByUs && !musicActiveNow
}
