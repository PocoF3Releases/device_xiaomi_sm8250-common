/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.lineageos.settings.speaker.CleaningTone

class ClearSpeakerTest {
    private val context = Context()
    private val audio = context.audio
    private val tone = CleaningTone(context)

    @Before
    fun resetFakes() {
        Handler.jobs.clear()
        MediaPlayer.onPrepare = {}
    }

    @After fun stopTone() = tone.stop()

    @Test
    fun communicationStopsPlaybackWithoutAFocusEvent() {
        assertTrue(tone.start())
        val media = MediaPlayer.latest
        assertEquals(listOf(30_000L), Handler.jobs.map { it.delay })
        audio.dispatchMode(AudioManager.MODE_IN_COMMUNICATION)
        Handler.drain()
        assertTrue(media.released)
        assertTrue(audio.listeners.isEmpty())
    }

    @Test
    fun communicationDuringPreparationPreventsPlayback() {
        MediaPlayer.onPrepare = { audio.dispatchMode(AudioManager.MODE_IN_COMMUNICATION) }
        assertFalse(tone.start())
        assertTrue(audio.listeners.isEmpty())
        assertTrue(Handler.jobs.isEmpty())
    }

    @Test
    fun staleCallbacksDoNotStopTheNewPlayerAndRouteLossDoes() {
        assertTrue(tone.start())
        val old = MediaPlayer.latest
        assertTrue(tone.start())
        val current = MediaPlayer.latest
        val headset = AudioDeviceInfo(8)
        old.routedDevice = headset
        old.route(old)
        old.failed(old, 1, 1)
        assertFalse(current.released)
        current.routedDevice = headset
        current.route(current)
        assertTrue(current.released)
        assertTrue(audio.listeners.isEmpty())
    }
}
