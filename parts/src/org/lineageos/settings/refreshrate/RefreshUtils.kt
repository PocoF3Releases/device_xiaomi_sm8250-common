/*
 * Copyright (C) 2020 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.refreshrate

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit
import org.lineageos.settings.PerAppProfiles
import org.lineageos.settings.utils.PartsPreferences

class RefreshUtils(context: Context) {
    companion object {
        const val STATE_DEFAULT = 0
        const val STATE_STANDARD = 1
        const val STATE_EXTREME = 2
        private const val ACTIVE = "refresh_override_active"
        private const val BASE_MIN = "refresh_base_min"
        private const val BASE_PEAK = "refresh_base_peak"
        private const val APPLIED_MIN = "refresh_applied_min"
        private const val APPLIED_PEAK = "refresh_applied_peak"
        private val PREFIXES = listOf("refresh.standard=", "refresh.extreme=")

        @JvmStatic
        fun startService(context: Context) {
            context.startService(Intent(context, RefreshService::class.java))
        }
    }

    private val app = context.applicationContext
    private val prefs = PartsPreferences.getDefaultSharedPreferences(app)

    private fun writeValue(value: String) {
        prefs.edit { putString("refresh_control", value) }
    }

    private fun getValue(): List<String> {
        val value = prefs.getString("refresh_control", null)?.split(':')
        if (
            value != null &&
                value.size == PREFIXES.size &&
                value.indices.all { value[it].startsWith(PREFIXES[it]) }
        )
            return value
        return PREFIXES.also { writeValue(it.joinToString(":")) }
    }

    private fun hasPackage(profile: String, packageName: String): Boolean =
        packageName.isNotEmpty() &&
            '=' in profile &&
            packageName in profile.substringAfter('=').split(',')

    fun writePackage(packageName: String, mode: Int) {
        // Before reading the current modes: binding may drop profiles of a previous signer.
        if (mode != STATE_DEFAULT) PerAppProfiles.bind(app, packageName)
        if (packageName.isEmpty()) return
        val modes =
            getValue()
                .map { profile ->
                    profile.substringBefore('=') +
                        "=" +
                        profile
                            .substringAfter('=')
                            .split(',')
                            .filter { it.isNotEmpty() && it != packageName }
                            .joinToString(",", postfix = "")
                            .let { if (it.isEmpty()) "" else "$it," }
                }
                .toMutableList()
        if (mode == STATE_STANDARD || mode == STATE_EXTREME) modes[mode - 1] += "$packageName,"
        writeValue(modes.joinToString(":"))
        startService(app)
    }

    fun getStateForPackage(packageName: String): Int {
        val modes = getValue()
        return when {
            hasPackage(modes[0], packageName) -> STATE_STANDARD
            hasPackage(modes[1], packageName) -> STATE_EXTREME
            else -> STATE_DEFAULT
        }
    }

    private fun readRate(key: String) = Settings.System.getString(app.contentResolver, key)

    // Older builds stored these baselines as floats. Keep them until that override ends.
    private fun baseline(key: String): String? =
        when (val value = prefs.all[key]) {
            is String -> value
            is Float -> value.toString()
            else -> null
        }

    private fun writeRates(min: String?, peak: String?): Boolean {
        val oldMin = readRate(Settings.System.MIN_REFRESH_RATE)
        if (!Settings.System.putString(app.contentResolver, Settings.System.MIN_REFRESH_RATE, min))
            return false
        if (
            !Settings.System.putString(app.contentResolver, Settings.System.PEAK_REFRESH_RATE, peak)
        ) {
            Settings.System.putString(app.contentResolver, Settings.System.MIN_REFRESH_RATE, oldMin)
            return false
        }
        return true
    }

    fun setGlobalRefreshRate(rate: Float): Boolean {
        val value = rate.toString()
        if (!writeRates(value, value)) return false
        if (prefs.getBoolean(ACTIVE, false)) {
            // Compare future external edits against the tile write, not the old app override.
            prefs.edit {
                putString(BASE_MIN, value)
                putString(BASE_PEAK, value)
                putFloat(APPLIED_MIN, rate)
                putFloat(APPLIED_PEAK, rate)
            }
        }
        return true
    }

    private fun captureBaseline() {
        if (!prefs.getBoolean(ACTIVE, false))
            prefs.edit {
                putString(BASE_MIN, readRate(Settings.System.MIN_REFRESH_RATE))
                putString(BASE_PEAK, readRate(Settings.System.PEAK_REFRESH_RATE))
                putBoolean(ACTIVE, true)
            }
    }

    private fun preserveExternalChanges() {
        if (!prefs.getBoolean(ACTIVE, false)) return
        val min = readRate(Settings.System.MIN_REFRESH_RATE)
        val peak = readRate(Settings.System.PEAK_REFRESH_RATE)
        val appliedMin = if (prefs.contains(APPLIED_MIN)) prefs.getFloat(APPLIED_MIN, 0f) else null
        prefs.edit {
            if (prefs.contains(APPLIED_PEAK) && min?.toFloatOrNull() != appliedMin)
                putString(BASE_MIN, min)
            if (prefs.contains(APPLIED_PEAK) && peak?.toFloatOrNull() != prefs.getFloat(APPLIED_PEAK, 0f))
                putString(BASE_PEAK, peak)
        }
    }

    fun restoreDefaultRates(): Boolean {
        if (!prefs.getBoolean(ACTIVE, false)) return true
        preserveExternalChanges()
        if (!writeRates(baseline(BASE_MIN), baseline(BASE_PEAK))) {
            Log.w("RefreshUtils", "Cannot restore refresh baseline")
            return false
        }
        prefs.edit {
            remove(ACTIVE)
            remove(BASE_MIN)
            remove(BASE_PEAK)
            remove(APPLIED_MIN)
            remove(APPLIED_PEAK)
        }
        return true
    }

    fun setRefreshRate(packageName: String): Boolean {
        // A profile saved for another signer of this package name is not applied.
        if (!PerAppProfiles.trusted(app, packageName)) return restoreDefaultRates()
        val state = getStateForPackage(packageName)
        if (state == STATE_DEFAULT) return restoreDefaultRates()
        preserveExternalChanges()
        captureBaseline()
        val peak = if (state == STATE_STANDARD) 60f else 120f
        // Leave an unset minimum to the platform unless an explicit minimum needs capping.
        val baselineMin = baseline(BASE_MIN)?.toFloatOrNull()
        val min = baselineMin?.let { minOf(it, peak) }
        if (!writeRates(min?.toString(), peak.toString())) {
            Log.w("RefreshUtils", "Cannot apply per-app refresh rate")
            restoreDefaultRates()
            return false
        }
        prefs.edit {
            if (min == null) remove(APPLIED_MIN) else putFloat(APPLIED_MIN, min)
            putFloat(APPLIED_PEAK, peak)
        }
        return true
    }
}
