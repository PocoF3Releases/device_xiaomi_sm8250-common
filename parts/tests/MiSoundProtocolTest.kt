/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import org.junit.Assert.*
import org.junit.Test
import org.lineageos.settings.misound.MiSoundEffect

class MiSoundProtocolTest {
    private val effect = MiSoundEffect(0, 0)

    @Test
    fun equalizerUsesAnAsciiCStringAndNativeBandIndex() {
        effect.setLevel(9, -1.5f)
        assertArrayEquals(intArrayOf(2, 9), effect.lastKey)
        assertArrayEquals(byteArrayOf(45, 49, 46, 53, 0), effect.lastPayload)
        assertTrue(
            runCatching { effect.setLevel(10, 1f) }.exceptionOrNull() is IllegalArgumentException
        )
        assertTrue(
            runCatching { effect.setLevel(1, Float.NaN) }.exceptionOrNull()
                is IllegalArgumentException
        )
    }

    @Test
    fun headsetListRejectsTruncationAndDecodesLittleEndian() {
        effect.reply = byteArrayOf(2, 0, 0, 0, 5, 0, 0, 0)
        assertArrayEquals(intArrayOf(), effect.getHeadsetList())
        effect.reply = byteArrayOf(2, 0, 0, 0, 5, 0, 0, 0, 0x20, 1, 0, 0)
        assertArrayEquals(intArrayOf(5, 0x120), effect.getHeadsetList())
    }

    @Test
    fun frameworkEnableFailureRollsBackNativeSwitch() {
        effect.frameworkEnableStatus = -3
        assertTrue(
            runCatching { effect.setEnabled(true) }.exceptionOrNull() is IllegalStateException
        )
        assertTrue(effect.hasExpectedEnabledState(false))
    }

    @Test
    fun featureControlsWriteExpectedNativeParameterIds() {
        effect.setMusic(1)
        effect.setHeadsetType(17)
        effect.setSurroundEnabled(true)
        effect.setEarCompensationEnabled(true)
        effect.setEarCompensationPreset(3)
        effect.setHifiMode(1)
        effect.setScenario(4)
        effect.setEnabled(true)
        assertEquals(
            mapOf(1 to 17, 4 to 1, 8 to 1, 9 to 1, 14 to 3, 15 to 4, 20 to 1, 25 to 1),
            effect.parameters,
        )
        assertTrue(effect.hasExpectedEnabledState(true))
        effect.setEnabled(false)
        assertTrue(effect.hasExpectedEnabledState(false))
    }
}
