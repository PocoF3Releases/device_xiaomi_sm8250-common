/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import android.content.Context
import android.provider.Settings.System.MIN_REFRESH_RATE
import android.provider.Settings.System.PEAK_REFRESH_RATE
import org.junit.Assert.*
import org.junit.Test
import org.lineageos.settings.refreshrate.RefreshUtils
import org.lineageos.settings.utils.PartsPreferences

class RefreshTest {
    private val context = Context()
    private val resolver = context.contentResolver
    private val rates = resolver.rates
    private val utils = RefreshUtils(context)
    private val pkg = "com.example.game"

    init {
        utils.writePackage(pkg, RefreshUtils.STATE_STANDARD)
    }

    @Test
    fun unsetPlatformDefaultsSurviveAnOverride() {
        assertTrue(utils.setRefreshRate(pkg))
        assertEquals(mapOf(PEAK_REFRESH_RATE to "60.0"), rates)
        assertTrue(RefreshUtils(context).restoreDefaultRates())
        assertTrue(rates.isEmpty())
    }

    @Test
    fun externalChangesAndDeletionSurvive() {
        rates[MIN_REFRESH_RATE] = "90"
        rates[PEAK_REFRESH_RATE] = "120"
        assertTrue(utils.setRefreshRate(pkg))
        assertEquals("60.0", rates[MIN_REFRESH_RATE])
        rates[MIN_REFRESH_RATE] = "40"
        rates.remove(PEAK_REFRESH_RATE)
        assertTrue(utils.restoreDefaultRates())
        assertEquals(mapOf(MIN_REFRESH_RATE to "40"), rates)
    }

    @Test
    fun quickSettingsChoiceBecomesTheNewBaseline() {
        assertTrue(utils.setRefreshRate(pkg))
        assertTrue(utils.setGlobalRefreshRate(120f))
        assertTrue(utils.setRefreshRate(pkg))
        assertTrue(utils.setRefreshRate("com.example.home"))
        assertEquals(mapOf(MIN_REFRESH_RATE to "120.0", PEAK_REFRESH_RATE to "120.0"), rates)
    }

    @Test
    fun externalChangeAfterQuickSettingsCanMatchThePreviousOverride() {
        assertTrue(utils.setRefreshRate(pkg))
        assertTrue(utils.setGlobalRefreshRate(120f))
        assertEquals(mapOf(MIN_REFRESH_RATE to "120.0", PEAK_REFRESH_RATE to "120.0"), rates)
        rates.remove(MIN_REFRESH_RATE)
        rates[PEAK_REFRESH_RATE] = "60.0"
        assertTrue(utils.restoreDefaultRates())
        assertEquals(mapOf(PEAK_REFRESH_RATE to "60.0"), rates)
    }

    @Test
    fun peakWriteFailureRollsBackTheMinimum() {
        resolver.failOnce = PEAK_REFRESH_RATE
        assertFalse(utils.setRefreshRate(pkg))
        assertTrue(rates.isEmpty())
    }

    @Test
    fun legacyFloatBackupSurvivesUpgrade() {
        PartsPreferences.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean("refresh_override_active", true)
            .putFloat("refresh_base_min", 48f)
            .putFloat("refresh_base_peak", 90f)
            .putFloat("refresh_applied_min", 48f)
            .putFloat("refresh_applied_peak", 60f)
            .apply()
        rates[MIN_REFRESH_RATE] = "48"
        rates[PEAK_REFRESH_RATE] = "60"
        assertTrue(utils.restoreDefaultRates())
        assertEquals(mapOf(MIN_REFRESH_RATE to "48.0", PEAK_REFRESH_RATE to "90.0"), rates)
    }
}
