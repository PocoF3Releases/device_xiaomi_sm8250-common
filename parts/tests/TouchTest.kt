/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import android.content.Context
import android.os.Build
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.lineageos.settings.thermal.AliothTouchProfile
import vendor.xiaomi.hardware.touchfeature.V1_0.ITouchFeature

class TouchTest {
    private val context = Context()
    private val prefs = context.getSharedPreferences("touch", Context.MODE_PRIVATE)
    private val pkg = "com.example.game"
    private val commands = mutableListOf<String>()
    private val hal =
        object : ITouchFeature {
            override fun resetTouchMode(mode: Int): Int {
                commands += "reset:$mode"
                return 0
            }

            override fun getTouchModeMinValue(mode: Int) = 1

            override fun getTouchModeMaxValue(mode: Int) = if (mode == 6) 3 else 5

            override fun setTouchMode(mode: Int, value: Int): Int {
                commands += "set:$mode:$value"
                return 0
            }
        }

    @Before
    fun resetFakes() {
        Build.DEVICE = "alioth"
    }

    @Test
    fun presetsAreAppliedAfterManualModesAndZeroResets() {
        prefs
            .edit()
            .putInt(AliothTouchProfile.key(pkg, "touch_stability"), 4)
            .putInt(AliothTouchProfile.key(pkg, "touch_expert"), 2)
            .apply()
        assertTrue(AliothTouchProfile.apply(hal, prefs, pkg))
        assertEquals(listOf("reset:4", "set:5:4", "set:6:2"), commands)
    }

    @Test
    fun unsupportedDeviceAndOutOfRangeValuesNeverReachHal() {
        assertFalse(AliothTouchProfile.applyMode(hal, 6, 4))
        Build.DEVICE = "apollo"
        assertTrue(AliothTouchProfile.apply(hal, prefs, pkg))
        assertTrue(commands.isEmpty())
    }
}
