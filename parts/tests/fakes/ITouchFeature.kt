/* SPDX-License-Identifier: Apache-2.0 */
package vendor.xiaomi.hardware.touchfeature.V1_0

interface ITouchFeature {
    fun resetTouchMode(mode: Int): Int

    fun getTouchModeMinValue(mode: Int): Int

    fun getTouchModeMaxValue(mode: Int): Int

    fun setTouchMode(mode: Int, value: Int): Int
}
