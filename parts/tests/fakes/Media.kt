/* SPDX-License-Identifier: Apache-2.0 */
package android.media

import android.content.ResourceFd
import android.os.Handler
import java.util.concurrent.Executor

class AudioManager {
    var mode: Int = 0
    val listeners = linkedMapOf<OnModeChangedListener, Executor>()

    fun interface OnModeChangedListener {
        fun onModeChanged(mode: Int)
    }

    fun addOnModeChangedListener(e: Executor, l: OnModeChangedListener) {
        listeners[l] = e
    }

    fun removeOnModeChangedListener(l: OnModeChangedListener) {
        listeners.remove(l)
    }

    fun getDevices(flags: Int) = arrayOf(AudioDeviceInfo())

    fun requestAudioFocus(r: AudioFocusRequest) = AUDIOFOCUS_REQUEST_GRANTED

    fun abandonAudioFocusRequest(r: AudioFocusRequest) = AUDIOFOCUS_REQUEST_GRANTED

    fun dispatchMode(newMode: Int) {
        mode = newMode
        listeners.toList().forEach { (l, e) -> e.execute { l.onModeChanged(newMode) } }
    }

    companion object {
        const val MODE_NORMAL = 0
        const val MODE_IN_COMMUNICATION = 3
        const val GET_DEVICES_OUTPUTS = 2
        const val STREAM_MUSIC = 3
        const val AUDIOFOCUS_GAIN_TRANSIENT = 2
        const val AUDIOFOCUS_GAIN = 1
        const val AUDIOFOCUS_REQUEST_GRANTED = 1
    }
}

class AudioAttributes {
    class Builder {
        fun setUsage(v: Int) = this

        fun setContentType(v: Int) = this

        fun build() = AudioAttributes()
    }

    companion object {
        const val USAGE_MEDIA = 1
        const val CONTENT_TYPE_MUSIC = 2
    }
}

class AudioFocusRequest {
    class Builder(v: Int) {
        fun setAudioAttributes(v: AudioAttributes) = this

        fun setWillPauseWhenDucked(v: Boolean) = this

        fun setOnAudioFocusChangeListener(l: (Int) -> Unit, h: Handler) = this

        fun build() = AudioFocusRequest()
    }
}

class AudioDeviceInfo(val type: Int = TYPE_BUILTIN_SPEAKER) {
    companion object {
        const val TYPE_BUILTIN_SPEAKER = 2
    }
}

class MediaPlayer {
    var isLooping = false
    var released = false
    var routedDevice: AudioDeviceInfo? = AudioDeviceInfo()
    lateinit var route: (MediaPlayer) -> Unit
    lateinit var failed: (MediaPlayer, Int, Int) -> Boolean

    fun addOnRoutingChangedListener(l: (MediaPlayer) -> Unit, h: Handler) {
        route = l
    }

    fun setOnErrorListener(l: (MediaPlayer, Int, Int) -> Boolean) {
        failed = l
    }

    fun setPreferredDevice(d: AudioDeviceInfo) = true

    fun setAudioAttributes(v: AudioAttributes) {}

    fun setDataSource(v: ResourceFd) {}

    fun setVolume(l: Float, r: Float) {}

    fun prepare() {
        onPrepare()
    }

    fun start() {
        latest = this
    }

    fun release() {
        released = true
    }

    companion object {
        lateinit var latest: MediaPlayer
        var onPrepare: () -> Unit = {}
    }
}
