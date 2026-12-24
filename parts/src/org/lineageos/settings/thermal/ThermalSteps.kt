/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

/** A limit that applies from [celsius] upwards, or on a cool phone when [celsius] is null. */
data class ThermalStep(val celsius: Int?, val limit: Double)

object ThermalSteps {
    /**
     * Xiaomi uses triggers such as 15 °C for limits that are meant to be permanent. A phone in use
     * is always warmer than this, so describe them as the cool-phone limit and not as a slowdown.
     */
    private const val ALWAYS_ACTIVE_BELOW = 30

    /** Keep only the triggers that lower the limit; some configs list "full speed" as a step. */
    fun build(triggers: IntArray, limits: List<Double>, full: Double): List<ThermalStep> {
        val steps = mutableListOf(ThermalStep(null, full))
        for (i in 0 until minOf(triggers.size, limits.size)) {
            val limit = minOf(limits[i], full)
            if (triggers[i] < ALWAYS_ACTIVE_BELOW) steps[0] = ThermalStep(null, limit)
            else if (limit < steps.last().limit) steps += ThermalStep(triggers[i], limit)
        }
        return steps
    }
}
