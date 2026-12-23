/*
 * Copyright (C) 2020 Paranoid Android
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.speaker

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.lineageos.settings.R

/**
 * Plays the speaker cleaning tone, on the built-in speaker only and never during a call.
 *
 * Each speaker gets the tones that move its cone the most before the amplifier's protection steps
 * in: 560 to 1050 Hz on the right channel for the bottom speaker, which resonates near 850 Hz, and
 * 850 to 1250 Hz on the left channel for the earpiece. The amplifier removes tones below 130 Hz.
 */
class CleaningTone(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var manager: AudioManager? = null
    private var modeListener: AudioManager.OnModeChangedListener? = null
    var playing by mutableStateOf(false)
        private set

    fun start(): Boolean {
        stop()
        val audio = context.getSystemService(AudioManager::class.java) ?: return false
        manager = audio
        if (audio.mode != AudioManager.MODE_NORMAL) return false
        val speaker =
            audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            } ?: return false
        val attributes =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        try {
            val request =
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attributes)
                    .setWillPauseWhenDucked(true)
                    .setOnAudioFocusChangeListener(
                        { change -> if (change != AudioManager.AUDIOFOCUS_GAIN) stop() },
                        handler,
                    )
                    .build()
            focus = request
            if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                stop()
                return false
            }
            val media = MediaPlayer()
            player = media
            val listener = AudioManager.OnModeChangedListener { mode ->
                if (player === media && mode != AudioManager.MODE_NORMAL) stop()
            }
            audio.addOnModeChangedListener({ handler.post(it) }, listener)
            modeListener = listener
            media.setAudioAttributes(attributes)
            context.resources.openRawResourceFd(R.raw.clear_speaker_sound).use { media.setDataSource(it) }
            if (!media.setPreferredDevice(speaker)) {
                stop()
                return false
            }
            media.addOnRoutingChangedListener(
                { router ->
                    if (player === router) {
                        val routed = router.routedDevice
                        if (routed != null && routed.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
                            stop()
                    }
                },
                handler,
            )
            media.setOnErrorListener { failedPlayer, _, _ ->
                if (player === failedPlayer) stop()
                true
            }
            media.isLooping = true
            media.setVolume(1f, 1f)
            media.prepare()
            if (audio.mode != AudioManager.MODE_NORMAL) {
                stop()
                return false
            }
            media.start()
            playing = true
            handler.postDelayed({ stop() }, DURATION_MS.toLong())
            return true
        } catch (error: Exception) {
            Log.e("ClearSpeaker", "Failed to play speaker cleaning sound", error)
            stop()
            return false
        }
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        val media = player
        player = null
        val listener = modeListener
        modeListener = null
        if (listener != null) {
            try {
                manager?.removeOnModeChangedListener(listener)
            } catch (error: RuntimeException) {
                Log.w("ClearSpeaker", "Cannot unregister audio mode listener", error)
            }
        }
        media?.release()
        focus?.let { manager?.abandonAudioFocusRequest(it) }
        focus = null
        manager = null
        playing = false
    }

    companion object {
        const val DURATION_MS = 30_000
    }
}
