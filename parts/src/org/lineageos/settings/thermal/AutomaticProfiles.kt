/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.thermal

import android.Manifest
import android.app.ActivityManager.RunningTaskInfo
import android.app.WindowConfiguration
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.MediaStore
import android.telecom.ConnectionService
import android.telecom.TelecomManager
import android.util.Log
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.zip.ZipFile

/**
 * Finds out what the visible apps are doing: which one is a game, which one has the camera open and
 * which one holds the call. It asks Android instead of keeping lists of app names.
 */
class AutomaticProfiles(private val context: Context) {
    private val packages = context.packageManager
    private val audio = context.getSystemService(AudioManager::class.java)
    private val telecom = context.getSystemService(TelecomManager::class.java)

    fun isInCall() =
        audio?.mode == AudioManager.MODE_IN_CALL ||
            audio?.mode == AudioManager.MODE_IN_COMMUNICATION

    fun isAtEar() =
        audio?.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE

    /**
     * Apps that use call audio or the microphone while a call over the internet is active. Android
     * does not say who set the audio mode. Only apps that make calls count, see [makesCalls].
     */
    private fun callers(): Set<Int> {
        val audio = audio ?: return emptySet()
        if (audio.mode != AudioManager.MODE_IN_COMMUNICATION) return emptySet()
        val playing =
            audio.activePlaybackConfigurations
                .filter {
                    it.audioAttributes.usage == AudioAttributes.USAGE_VOICE_COMMUNICATION
                }
                .map { it.clientUid }
        val recording =
            audio.activeRecordingConfigurations.filter { !it.isClientSilenced }.map { it.clientUid }
        return (playing + recording).toSet()
    }

    fun inspect(
        tasks: List<RunningTaskInfo>,
        cameraUsers: Collection<String>,
        chosen: (String) -> Int?,
        decided: (Situation, String) -> Boolean?,
    ): List<VisibleApp> {
        val seen = tasks.filter { it.isVisible && it.topActivity != null }
        if (seen.isEmpty()) return emptyList()
        val phoneCall = audio?.mode == AudioManager.MODE_IN_CALL
        val callers = callers()
        val camera = cameraPackage()
        return seen.map { task ->
            val name = task.topActivity!!.packageName
            val info = task.topActivityInfo?.applicationInfo ?: applicationInfo(name)
            val phoneApp = isPhoneApp(name)
            val usesCamera = name in cameraUsers
            val game = info != null && isGame(info)
            val makesCalls = phoneApp || makesCalls(name)
            VisibleApp(
                focused = task.isFocused,
                floating = task.windowingMode == WindowConfiguration.WINDOWING_MODE_PINNED,
                chosen = chosen(name),
                game = game,
                // A camera app can declare itself a game by mistake; a game can use the camera.
                cameraApp = name == camera || (game && usesCamera && takesPictures(name)),
                // Scanning a code or taking one photo in another app is no reason for a profile.
                usesCamera =
                    usesCamera &&
                        (decided(Situation.CAMERA, name)
                            ?: (makesCalls || name == camera || takesPictures(name))),
                inCall =
                    (decided(Situation.CALL, name) ?: makesCalls) &&
                        ((phoneCall && phoneApp) || info?.uid in callers),
                phoneApp = phoneApp,
                home =
                    task.topActivityType == WindowConfiguration.ACTIVITY_TYPE_HOME ||
                        task.topActivityType == WindowConfiguration.ACTIVITY_TYPE_RECENTS,
                name = name,
            )
                .adjusted { decided(it, name) }
        }
    }

    /** What [packageName] gets while nothing else is going on. */
    fun usualFor(packageName: String, decided: (Situation, String) -> Boolean?): Situation? {
        val info = applicationInfo(packageName) ?: return null
        return AutomaticSelection.usual(
            VisibleApp(
                game = isGame(info),
                cameraApp = packageName == cameraPackage(),
                home = isHome(packageName),
            )
                .adjusted { decided(it, packageName) }
        )
    }

    /**
     * The apps of [names] that can take part in [situation], and whether they do by themselves.
     * May read APKs: not for the main thread.
     */
    fun candidates(situation: Situation, names: List<String>): Map<String, Boolean> =
        when (situation) {
            Situation.GAME ->
                names.mapNotNull { applicationInfo(it) }
                    .filter { !isHome(it.packageName) }
                    .associate { it.packageName to isGame(it, wait = true) }
            Situation.CAMERA ->
                asksFor(Manifest.permission.CAMERA, names).associateWith {
                    it == cameraPackage() || takesPictures(it) || makesCalls(it)
                }
            // Many apps ask for the microphone and never make a call. They are only offered.
            Situation.CALL ->
                (asksFor(Manifest.permission.RECORD_AUDIO, names) + names.filter(::isPhoneApp))
                    .associateWith { isPhoneApp(it) || makesCalls(it) }
            Situation.HOME -> names.filter(::isHome).associateWith { true }
        }

    private fun asksFor(permission: String, names: List<String>): Set<String> =
        packages.packagesThatAskFor(permission).intersect(names.toSet())

    /** An app that makes calls registers a call service with Android. */
    private fun makesCalls(packageName: String) =
        packages
            .queryIntentServices(
                Intent(ConnectionService.SERVICE_INTERFACE).setPackage(packageName),
                PackageManager.MATCH_DISABLED_COMPONENTS,
            )
            .isNotEmpty()

    private fun PackageManager.packagesThatAskFor(permission: String): Set<String> =
        getInstalledPackages(PackageManager.GET_PERMISSIONS)
            .filter { it.requestedPermissions?.contains(permission) == true }
            .map { it.packageName }
            .toSet()

    private fun applicationInfo(packageName: String): ApplicationInfo? =
        try {
            packages.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }

    private fun isPhoneApp(packageName: String) =
        packageName == telecom?.systemDialerPackage || packageName == telecom?.defaultDialerPackage

    private fun isGame(info: ApplicationInfo, wait: Boolean = false): Boolean {
        @Suppress("DEPRECATION")
        if (
            info.category == ApplicationInfo.CATEGORY_GAME ||
                (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        )
            return true
        if (info.category != ApplicationInfo.CATEGORY_UNDEFINED || info.isSystemApp) return false
        val key = info.sourceDir ?: return false
        engines[key]?.let {
            return it
        }
        if (wait) return hasEngine(info).also { engines[key] = it }
        // Reading a large APK takes a moment. The profile follows as soon as it is known.
        if (pending.add(key))
            reader.execute {
                engines[key] = hasEngine(info)
                pending.remove(key)
                if (engines[key] == true) onGameFound?.invoke()
            }
        return false
    }

    private fun hasEngine(info: ApplicationInfo): Boolean =
        (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).any { path ->
            try {
                ZipFile(path).use { zip ->
                    GameEngines.isIn(zip.entries().asSequence().map { it.name })
                }
            } catch (error: IOException) {
                Log.d("AutomaticProfiles", "Cannot read the APK of ${info.packageName}", error)
                false
            }
        }

    private fun isHome(packageName: String) =
        packages
            .queryIntentActivities(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .setPackage(packageName),
                0,
            )
            .any { it.priority >= 0 }

    private fun takesPictures(packageName: String) =
        listOf(
                MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
                MediaStore.INTENT_ACTION_VIDEO_CAMERA,
                MediaStore.ACTION_IMAGE_CAPTURE,
            )
            .any {
                packages
                    .queryIntentActivities(Intent(it).setPackage(packageName), 0)
                    .isNotEmpty()
            }

    private fun cameraPackage(): String? =
        packages
            .resolveActivity(
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                PackageManager.MATCH_DEFAULT_ONLY,
            )
            ?.activityInfo
            ?.packageName

    companion object {
        // An update of an app gets a new path, so old results are never used for it.
        private val engines = ConcurrentHashMap<String, Boolean>()
        private val pending = ConcurrentHashMap.newKeySet<String>()
        private val reader = Executors.newSingleThreadExecutor()

        /** Called from another thread when an app turned out to be a game. */
        @Volatile var onGameFound: (() -> Unit)? = null
    }
}
