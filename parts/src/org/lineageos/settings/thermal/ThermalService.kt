/*
 * Copyright (C) 2020 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.thermal

import android.app.ActivityManager.RunningTaskInfo
import android.app.ActivityTaskManager
import android.app.IActivityTaskManager
import android.app.Service
import android.app.TaskStackListener
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Display

/**
 * Applies thermal and touch profiles as apps come and go. Besides the visible windows it follows
 * the camera and calls, because both start and end without a change of the foreground app.
 */
class ThermalService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var destroyed = false
    private var screenOn = false
    private var receiverRegistered = false
    private var listenerRegistered = false
    private var touchApp: String? = null
    private var retryCount = 0
    private lateinit var utils: ThermalUtils
    private var tasks: IActivityTaskManager? = null
    private var audio: AudioManager? = null
    private var camera: CameraManager? = null
    private val cameraUsers = HashMap<String, String>()

    private val retry = Runnable { update(touch = true) }
    private val refresh = Runnable { update(settled = false) }
    // Windows report their visibility only when an animation has ended. Apps also close the camera
    // for a moment to change the lens, and call audio pauses between two streams.
    private val settle = Runnable { update() }

    private val listener =
        object : TaskStackListener() {
            override fun onTaskFocusChanged(taskId: Int, focused: Boolean) {
                if (focused) changed()
            }

            override fun onTaskStackChanged() = changed()

            override fun onActivityPinned(name: String?, user: Int, task: Int, root: Int) =
                changed()

            override fun onActivityUnpinned() = changed()
        }

    private val cameraListener =
        object : CameraManager.AvailabilityCallback() {
            override fun onCameraOpened(cameraId: String, packageId: String) {
                cameraUsers[cameraId] = packageId
                changed()
            }

            override fun onCameraClosed(cameraId: String) {
                cameraUsers.remove(cameraId)
                settleSoon()
            }
        }

    // The call screen opens before the call is connected.
    private val modeListener = AudioManager.OnModeChangedListener { changed() }
    private val routeListener = AudioManager.OnCommunicationDeviceChangedListener { changed() }
    private val playbackListener =
        object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>?) {
                if (utils.isInCall()) settleSoon()
            }
        }
    private val recordingListener =
        object : AudioManager.AudioRecordingCallback() {
            override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>?) {
                if (utils.isInCall()) settleSoon()
            }
        }

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                if (destroyed) return
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> screenOn = false
                    Intent.ACTION_SCREEN_ON -> screenOn = true
                }
                update(touch = true, settled = false)
                settleSoon()
            }
        }

    override fun onCreate() {
        super.onCreate()
        utils = ThermalUtils(this)
        tasks = ActivityTaskManager.getService()
        screenOn = getSystemService(PowerManager::class.java)?.isInteractive == true
        registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                // The app below the lock screen gets visible without a change of tasks.
                addAction(Intent.ACTION_USER_PRESENT)
            },
            Context.RECEIVER_NOT_EXPORTED,
        )
        receiverRegistered = true
        audio = getSystemService(AudioManager::class.java)
        audio?.let {
            it.addOnModeChangedListener(mainExecutor, modeListener)
            it.addOnCommunicationDeviceChangedListener(mainExecutor, routeListener)
            it.registerAudioPlaybackCallback(playbackListener, handler)
            it.registerAudioRecordingCallback(recordingListener, handler)
        }
        camera = getSystemService(CameraManager::class.java)
        try {
            camera?.registerAvailabilityCallback(cameraListener, handler)
        } catch (error: RuntimeException) {
            Log.w("ThermalService", "Cannot follow the camera", error)
        }
        AutomaticProfiles.onGameFound = { changed() }
        try {
            tasks?.let {
                it.registerTaskStackListener(listener)
                listenerRegistered = true
            }
        } catch (error: Exception) {
            Log.w("ThermalService", "Cannot register task listener", error)
        }
        update(touch = true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        update(touch = true)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        AutomaticProfiles.onGameFound = null
        audio?.let {
            it.removeOnModeChangedListener(modeListener)
            it.removeOnCommunicationDeviceChangedListener(routeListener)
            it.unregisterAudioPlaybackCallback(playbackListener)
            it.unregisterAudioRecordingCallback(recordingListener)
        }
        camera?.unregisterAvailabilityCallback(cameraListener)
        if (receiverRegistered)
            try {
                unregisterReceiver(receiver)
            } catch (error: RuntimeException) {
                Log.w("ThermalService", "Cannot unregister receiver", error)
            }
        if (listenerRegistered)
            try {
                tasks?.unregisterTaskStackListener(listener)
            } catch (error: Exception) {
                Log.w("ThermalService", "Cannot unregister task listener", error)
            }
        utils.resetTouchModes()
        utils.setDefaultThermalProfile()
        super.onDestroy()
    }

    /** Something may have changed. Called from any thread, often several times in a row. */
    private fun changed() {
        if (destroyed) return
        handler.removeCallbacks(refresh)
        handler.post(refresh)
        settleSoon()
    }

    private fun settleSoon() {
        if (destroyed) return
        handler.removeCallbacks(settle)
        handler.postDelayed(settle, SETTLE_MS)
    }

    private fun recordApply(applied: Boolean) {
        handler.removeCallbacks(retry)
        if (applied) {
            retryCount = 0
        } else if (!destroyed && retryCount < 3) {
            retryCount++
            handler.postDelayed(retry, 1000)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!destroyed && !utils.updateTouchRotation()) recordApply(false)
    }

    private fun runningTasks(): List<RunningTaskInfo>? =
        try {
            tasks?.getTasks(MAX_TASKS, false, false, Display.DEFAULT_DISPLAY)
        } catch (error: Exception) {
            Log.w("ThermalService", "Cannot query the visible apps", error)
            null
        }

    /** [touch] applies the touch settings again even if the app is still the same. */
    private fun update(touch: Boolean = false, settled: Boolean = true) {
        if (destroyed) return
        val running = if (screenOn) runningTasks() else emptyList()
        val thermal =
            utils.applyThermalProfile(running.orEmpty(), cameraUsers.values, screenOn, settled)
        val touched =
            running?.firstOrNull { it.isFocused && it.isVisible }?.topActivity?.packageName ?: ""
        val touchApplied =
            if (!touch && touched == touchApp) true
            else if (touched.isEmpty()) utils.resetTouchModes()
            else utils.applyTouchProfile(touched)
        touchApp = if (touchApplied) touched else null
        recordApply(running != null && thermal && touchApplied)
    }

    private companion object {
        const val SETTLE_MS = 1000L
        // Focused and visible tasks come first.
        const val MAX_TASKS = 12
    }
}
