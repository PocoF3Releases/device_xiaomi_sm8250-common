/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.display

import android.content.Context
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The brightness on the scale of the system's slider, which is not linear. */
fun brightnessPercent(context: Context): Int? {
    val info = context.display.brightnessInfo ?: return null
    val range = info.brightnessMaximum - info.brightnessMinimum
    if (range <= 0f) return null
    val linear = ((info.brightness - info.brightnessMinimum) / range).coerceIn(0f, 1f) * 12f
    // Hybrid log-gamma, as in SettingsLib's BrightnessUtils.
    val gamma =
        if (linear <= 1f) sqrt(linear) * 0.5f
        else 0.17883277f * ln(linear - 0.28466892f) + 0.55991073f
    return (gamma * 100).roundToInt().coerceIn(0, 100)
}
