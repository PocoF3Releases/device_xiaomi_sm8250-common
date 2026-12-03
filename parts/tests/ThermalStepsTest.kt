/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import org.junit.Assert.assertEquals
import org.junit.Test
import org.lineageos.settings.thermal.ThermalStep
import org.lineageos.settings.thermal.ThermalSteps

class ThermalStepsTest {
    @Test
    fun aTriggerBelowRoomUseIsThePermanentLimit() {
        // thermal-normal.conf, prime core
        assertEquals(
            listOf(ThermalStep(null, 2745.6), ThermalStep(39, 2457.6), ThermalStep(41, 1862.4)),
            ThermalSteps.build(intArrayOf(15, 39, 41), listOf(2745.6, 2457.6, 1862.4), 3187.2),
        )
    }

    @Test
    fun aCoolPhoneRunsAtFullSpeedWithoutAPermanentLimit() {
        assertEquals(
            listOf(ThermalStep(null, 3187.2), ThermalStep(50, 844.8)),
            ThermalSteps.build(intArrayOf(50), listOf(844.8), 3187.2),
        )
    }

    @Test
    fun stepsThatDoNotLowerTheLimitAreNotShown() {
        // The GPU policy lists cooling state 0, which is full speed, at 41 °C.
        assertEquals(
            listOf(ThermalStep(null, 670.0), ThermalStep(43, 587.0), ThermalStep(45, 525.0)),
            ThermalSteps.build(intArrayOf(41, 43, 45), listOf(670.0, 587.0, 525.0), 670.0),
        )
    }
}
