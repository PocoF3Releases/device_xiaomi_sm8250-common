/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import android.content.Context
import android.provider.Settings.System.SCREEN_BRIGHTNESS
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.lineageos.settings.display.DisplayNodes
import org.lineageos.settings.display.DisplayUtils
import org.lineageos.settings.display.PanelOption
import org.lineageos.settings.utils.FileUtils

class DisplayTest {
    private val context = Context()
    private val resolver = context.contentResolver
    private val hbm = DisplayNodes.getHbmNode()
    private val brightness = DisplayNodes.getBacklight()
    private val maxBrightness = DisplayNodes.getBacklightMax()
    private val dcDimming = DisplayNodes.getDcDimmingNode()

    @Before
    fun resetPanel() {
        FileUtils.nodes.clear()
        FileUtils.failingNodes.clear()
        FileUtils.nodes.putAll(
            mapOf(hbm to "0", brightness to "95", maxBrightness to "2047", dcDimming to "0")
        )
        resolver.rates[SCREEN_BRIGHTNESS] = "73"
    }

    @Test
    fun hbmUsesThePanelMaximumAndRestoresTheOriginalBrightness() {
        assertTrue(DisplayUtils.setHbm(context, true))
        assertEquals("1", FileUtils.nodes[hbm])
        assertEquals("2047", FileUtils.nodes[brightness])
        assertEquals("255", resolver.rates[SCREEN_BRIGHTNESS])
        assertTrue(DisplayUtils.setHbm(context, false))
        assertEquals("0", FileUtils.nodes[hbm])
        assertEquals("73", resolver.rates[SCREEN_BRIGHTNESS])
    }

    @Test
    fun failedEnableRollsBackPanelAndSettings() {
        FileUtils.failingNodes += brightness
        assertFalse(DisplayUtils.setHbm(context, true))
        assertEquals("0", FileUtils.nodes[hbm])
        assertEquals("73", resolver.rates[SCREEN_BRIGHTNESS])
    }

    @Test
    fun failedBrightnessRestoreRetainsBackupForTheNextAttempt() {
        assertTrue(DisplayUtils.setHbm(context, true))
        resolver.failOnce = SCREEN_BRIGHTNESS
        assertFalse(DisplayUtils.setHbm(context, false))
        assertEquals("255", resolver.rates[SCREEN_BRIGHTNESS])
        assertTrue(DisplayUtils.setHbm(context, false))
        assertEquals("73", resolver.rates[SCREEN_BRIGHTNESS])
    }

    @Test
    fun unsupportedNodesDoNotToggleTheControl() {
        FileUtils.nodes.remove(dcDimming)
        FileUtils.nodes.remove(maxBrightness)
        assertFalse(DisplayUtils.setDcDimming(context, true))
        assertFalse(DisplayUtils.setHbm(context, true))
    }

    @Test
    fun panelOptionsAreRestoredOnlyIfTheUserTurnedThemOff() {
        PanelOption.values().forEach { FileUtils.nodes[it.path] = "1" }
        assertTrue(PanelOption.HEAT_DIMMING.set(context, false))
        // The kernel starts with everything on.
        PanelOption.values().forEach { FileUtils.nodes[it.path] = "1" }
        DisplayUtils.restore(context)
        assertFalse(PanelOption.HEAT_DIMMING.isEnabled())
        assertTrue(PanelOption.SUNLIGHT.isEnabled())
        assertTrue(PanelOption.HEAT_HBM_LIMIT.isEnabled())
    }

    @Test
    fun rejectedPanelOptionIsNotSaved() {
        val option = PanelOption.HEAT_DIMMING
        FileUtils.nodes[option.path] = "1"
        FileUtils.failingNodes += option.path
        assertFalse(option.set(context, false))
        FileUtils.failingNodes.clear()
        DisplayUtils.restore(context)
        assertTrue(option.isEnabled())
    }
}
