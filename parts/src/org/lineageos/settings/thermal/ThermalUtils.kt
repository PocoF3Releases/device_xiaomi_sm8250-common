/*
 * Copyright (C) 2020 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.thermal

import android.app.ActivityManager.RunningTaskInfo
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.*
import android.util.Log
import android.view.Display
import androidx.core.content.edit
import org.lineageos.settings.PerAppProfiles
import org.lineageos.settings.utils.FileUtils
import org.lineageos.settings.utils.PartsPreferences
import vendor.xiaomi.hardware.touchfeature.V1_0.ITouchFeature

class ThermalUtils(context: Context) {
    companion object {
        const val STATE_DEFAULT = 0
        val recent = RecentProfiles()

        /** Where the user's decision about an app is kept. */
        fun situationKey(situation: Situation, packageName: String) =
            "thermal_automatic_${situation.key}:$packageName"

        private const val SCONFIG = "/sys/class/thermal/thermal_message/sconfig"
        private const val MAP = "persist.sys.xiaomi.thermal.map"
        private val PREFIXES =
            listOf(
                "thermal.benchmark=",
                "thermal.browser=",
                "thermal.camera=",
                "thermal.dialer=",
                "thermal.gaming=",
                "thermal.streaming=",
                "thermal.navigation=",
                "thermal.alt_gaming=",
                "thermal.per_normal=",
                "thermal.per_class0=",
                "thermal.per_navigation=",
                "thermal.per_video=",
                "thermal.normal=",
            )

        @JvmStatic
        fun startService(context: Context) {
            ensureRegion()
            if (FileUtils.isFileWritable(SCONFIG))
                context.startService(Intent(context, ThermalService::class.java))
        }

        fun ensureRegion() {
            val hw = SystemProperties.get("ro.boot.hwversion", "")
            val india =
                listOf("9.21", "9.22", "9.29").any { hw.startsWith(it) } && isIndiaMapAvailable()
            val map = if (india) "india" else "global"
            if (SystemProperties.get(MAP, "") == map) return
            try {
                SystemProperties.set(MAP, map)
            } catch (error: RuntimeException) {
                Log.w("ThermalUtils", "Cannot initialize thermal map", error)
            }
        }

        fun isIndiaMapAvailable() = FileUtils.fileExists("/vendor/etc/thermal-map-india.conf")

        fun getCurrentSconfig(): Int? =
            FileUtils.readOneLine(SCONFIG)?.trim()?.toIntOrNull()?.takeIf { it >= 0 }

        fun getSelectedRegion() =
            if (SystemProperties.get(MAP, "") == "india" && isIndiaMapAvailable())
                ThermalProfiles.REGION_INDIA
            else ThermalProfiles.REGION_GLOBAL

        private fun touchFeature(): ITouchFeature? =
            try {
                ITouchFeature.getService()
            } catch (error: Exception) {
                Log.d("ThermalUtils", "Touch HAL unavailable", error)
                null
            }
    }

    private val app = context.applicationContext
    private val prefs = PartsPreferences.getDefaultSharedPreferences(app)
    private val display =
        app.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    private val automatic = AutomaticProfiles(app)
    // Looked up when a profile is applied. Asking whether an app has one must stay cheap.
    private var hal: ITouchFeature? = null
    private var touchChanged = false
    private var lastPick: AutomaticSelection.Pick? = null
    // A recreated service cannot assume the kernel is at defaults.
    private var touchNeedsReset = AliothTouchProfile.isSupported()

    fun getBaseSconfig(): Int =
        ThermalProfiles.replacement(prefs.getInt("thermal_base_sconfig", 0)).let {
            if (ThermalProfiles.findBySconfig(getSelectedRegion(), it) != null) it else 0
        }

    fun setBaseSconfig(sconfig: Int): Boolean {
        if (ThermalProfiles.findBySconfig(getSelectedRegion(), sconfig) == null) return false
        prefs.edit { putInt("thermal_base_sconfig", sconfig) }
        startService(app)
        return true
    }

    fun isAutomaticEnabled(): Boolean = prefs.getBoolean("thermal_automatic", true)

    fun setAutomaticEnabled(enabled: Boolean) {
        prefs.edit { putBoolean("thermal_automatic", enabled) }
        startService(app)
    }

    /** A system profile that was chosen on purpose applies everywhere. */
    fun isAutomaticActive(): Boolean = isAutomaticEnabled() && getBaseSconfig() == 0

    fun getSituationSconfig(situation: Situation): Int {
        val saved = prefs.getInt("thermal_automatic_${situation.key}", situation.sconfig)
        return if (ThermalProfiles.findBySconfig(getSelectedRegion(), saved) != null) saved
        else situation.sconfig
    }

    fun setSituationSconfig(situation: Situation, sconfig: Int) {
        prefs.edit { putInt("thermal_automatic_${situation.key}", sconfig) }
        startService(app)
    }

    /** What the user decided about an app, null if nothing. */
    private fun decided(situation: Situation, packageName: String): Boolean? {
        val key = situationKey(situation, packageName)
        return if (prefs.contains(key)) prefs.getBoolean(key, true) else null
    }

    /** [usual] is what applies while the user has not decided. */
    fun isInSituation(situation: Situation, packageName: String, usual: Boolean): Boolean =
        decided(situation, packageName) ?: usual

    fun setInSituation(situation: Situation, packageName: String, member: Boolean, usual: Boolean) {
        val key = situationKey(situation, packageName)
        prefs.edit { if (member == usual) remove(key) else putBoolean(key, member) }
        startService(app)
    }

    fun getSituationApps(situation: Situation, names: List<String>): Map<String, Boolean> =
        automatic.candidates(situation, names)

    /** The profile that [packageName] gets by itself while it is the only app in use. */
    fun getAutomaticProfile(packageName: String): ThermalProfiles.Profile? {
        if (!isAutomaticActive()) return null
        val situation = automatic.usualFor(packageName, ::decided) ?: return null
        return ThermalProfiles.findBySconfig(getSelectedRegion(), getSituationSconfig(situation))
    }

    private fun sconfigFor(pick: AutomaticSelection.Pick): Int {
        pick.chosen?.let {
            return it
        }
        val situation = pick.situation ?: return getBaseSconfig()
        val sconfig = getSituationSconfig(situation)
        // The calls profile keeps the phone cool at the ear, but makes a chat app slow to use.
        return if (pick.awayFromEar && sconfig == Situation.CALL.sconfig)
            AutomaticSelection.CALL_AWAY_FROM_EAR
        else sconfig
    }

    /** The profile that the user gave this app. One saved for another signer does not count. */
    private fun chosenSconfig(packageName: String): Int? {
        if (!PerAppProfiles.trusted(app, packageName)) return null
        val state = getStateForPackage(packageName)
        if (state == STATE_DEFAULT) return null
        return ThermalProfiles.findByStorageState(getSelectedRegion(), state)?.sconfig
    }

    /**
     * Applies the profile for everything that is visible, also when only a call is left. While
     * windows still move, nothing may be visible for a moment. Unless [settled], the last profile
     * is kept then instead of going back and forth.
     */
    fun applyThermalProfile(
        tasks: List<RunningTaskInfo>,
        cameraUsers: Collection<String>,
        screenOn: Boolean,
        settled: Boolean,
    ): Boolean {
        val pick =
            AutomaticSelection.pick(
                if (screenOn) automatic.inspect(tasks, cameraUsers, ::chosenSconfig, ::decided)
                else emptyList(),
                screenOn,
                automatic.isInCall(),
                automatic.isAtEar(),
                isAutomaticActive(),
            )
        if (!settled && screenOn && pick == AutomaticSelection.Pick()) return true
        val sconfig = sconfigFor(pick)
        if (pick != AutomaticSelection.Pick() && pick != lastPick)
            recent.add(pick.app, sconfig, System.currentTimeMillis())
        lastPick = pick
        if (getCurrentSconfig() == sconfig) return true
        Log.i("ThermalUtils", "Profile $sconfig for $pick")
        return writeThermalState(sconfig)
    }

    fun isInCall() = automatic.isInCall()

    private fun writeValue(value: List<String>) {
        prefs.edit { putString("thermal_control", value.joinToString(":")) }
    }

    private fun getValue(): List<String> {
        val saved = prefs.getString("thermal_control", null)?.split(':')
        if (
            saved != null &&
                saved.isNotEmpty() &&
                saved.size <= PREFIXES.size &&
                saved.indices.all { saved[it].startsWith(PREFIXES[it]) }
        ) {
            val modes = ProfileMigration.migrate(saved + PREFIXES.drop(saved.size))
            if (modes != saved) writeValue(modes)
            return modes
        }
        return PREFIXES.also { writeValue(it) }
    }

    fun writePackage(packageName: String, state: Int) {
        // Before reading the current maps: binding may drop profiles of a previous signer.
        if (state != STATE_DEFAULT) PerAppProfiles.bind(app, packageName)
        if (
            packageName.isEmpty() ||
                (state != STATE_DEFAULT &&
                    ThermalProfiles.findByStorageState(getSelectedRegion(), state) == null)
        )
            return
        val modes =
            getValue()
                .map { profile ->
                    profile.substringBefore('=') +
                        "=" +
                        profile
                            .substringAfter('=')
                            .split(',')
                            .filter { it.isNotEmpty() && it != packageName }
                            .joinToString(",")
                            .let { if (it.isEmpty()) "" else "$it," }
                }
                .toMutableList()
        if (state in 1..PREFIXES.size) modes[state - 1] += "$packageName,"
        writeValue(modes)
        startService(app)
    }

    fun getStateForPackage(packageName: String): Int {
        if (packageName.isEmpty()) return STATE_DEFAULT
        val index = getValue().indexOfFirst { packageName in it.substringAfter('=').split(',') }
        return if (index < 0) STATE_DEFAULT else index + 1
    }

    private fun writeThermalState(state: Int): Boolean {
        val applied = FileUtils.writeLine(SCONFIG, state.toString())
        if (!applied) Log.w("ThermalUtils", "Cannot write thermal state $state")
        return applied
    }

    fun setDefaultThermalProfile(): Boolean = writeThermalState(getBaseSconfig())

    /** Touch settings follow the app that is being touched. */
    fun applyTouchProfile(foreground: String): Boolean =
        updateTouchModes(if (PerAppProfiles.trusted(app, foreground)) foreground else "")

    private fun updateTouchModes(packageName: String): Boolean {
        val alioth = AliothTouchProfile.isSupported()
        if (!resetTouchModes()) return false
        val saved = prefs.getString(packageName, null)
        if (saved.isNullOrEmpty()) return true
        val values = saved.split(',').map { it.toIntOrNull() }
        if (values.size != 4 || values.any { it == null }) return true
        val game = values[0]!!
        if (alioth && game != 1) return true
        if (hal == null) hal = touchFeature()
        val touch = hal ?: return false
        val response = values[1]!!
        val sensitivity = values[2]!!
        val edge = values[3]!!
        val active = if (alioth) game else if (response != 0 && sensitivity != 0 && edge != 0) 1 else 0
        try {
            val mainApplied =
                if (alioth)
                    AliothTouchProfile.applyMode(touch, Constants.MODE_TOUCH_TOLERANCE, sensitivity) &&
                        AliothTouchProfile.applyMode(touch, Constants.MODE_TOUCH_UP_THRESHOLD, response)
                else
                    touch.setTouchMode(Constants.MODE_TOUCH_TOLERANCE, sensitivity) == 0 &&
                        touch.setTouchMode(Constants.MODE_TOUCH_UP_THRESHOLD, response) == 0
            val applied =
                mainApplied &&
                    touch.setTouchMode(Constants.MODE_TOUCH_EDGE_FILTER, edge) == 0 &&
                    touch.setTouchMode(Constants.MODE_TOUCH_GAME_MODE, game) == 0 &&
                    touch.setTouchMode(Constants.MODE_TOUCH_ACTIVE_MODE, active) == 0 &&
                    (game != 1 || AliothTouchProfile.apply(touch, prefs, packageName))
            if (!applied) {
                touchNeedsReset = true
                resetBestEffort()
                return false
            }
            touchChanged = true
            return updateTouchRotation()
        } catch (error: RemoteException) {
            Log.w("ThermalUtils", "Cannot apply touch profile", error)
            touchNeedsReset = true
            resetBestEffort()
            hal = null
            return false
        }
    }

    private fun resetBestEffort(): Boolean {
        if (hal == null) hal = touchFeature()
        val touch = hal ?: return false
        // Alioth reset 0 restores modes 0..7 and preserves orientation and gesture/power modes.
        val modes = if (AliothTouchProfile.isSupported()) listOf(0) else listOf(0, 1, 2, 3, 7, 8)
        var applied = true
        modes.forEach {
            try {
                if (touch.resetTouchMode(it) != 0) applied = false
            } catch (error: RemoteException) {
                Log.d("ThermalUtils", "Cannot reset touch mode $it", error)
                applied = false
                hal = null
            }
        }
        return applied
    }

    fun resetTouchModes(): Boolean {
        if (!touchChanged && !touchNeedsReset) return true
        val applied = resetBestEffort()
        if (applied) {
            touchChanged = false
            touchNeedsReset = false
        }
        return applied
    }

    fun updateTouchRotation(): Boolean {
        if (!touchChanged || display == null) return true
        val touch = hal ?: return false
        return try {
            (touch.setTouchMode(Constants.MODE_TOUCH_ROTATION, display.rotation) == 0).also {
                if (!it) touchNeedsReset = true
            }
        } catch (error: RemoteException) {
            Log.w("ThermalUtils", "Cannot update touch rotation", error)
            touchNeedsReset = true
            hal = null
            false
        }
    }
}
