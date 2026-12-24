/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

import android.content.Context
import android.icu.util.MeasureUnit
import org.lineageos.settings.R
import org.lineageos.settings.compose.formatUnit
import org.lineageos.settings.utils.FileUtils

/** Turns a thermal policy into localized text. All numbers come from [ThermalProfiles]. */
class ThermalDetails(private val context: Context) {
    data class Limits(val title: String, val full: Double, val steps: List<ThermalStep>)

    data class Effect(val title: String, val value: String)

    private val locale = context.resources.configuration.locales[0]

    fun temperature(celsius: Int): String = unit(celsius, MeasureUnit.CELSIUS, 0)

    fun speed(mhz: Double): String =
        if (mhz >= 1000) unit(mhz / 1000, MeasureUnit.GIGAHERTZ, 2)
        else unit(Math.round(mhz), MeasureUnit.MEGAHERTZ, 0)

    private fun unit(value: Number, unit: MeasureUnit, decimals: Int) =
        formatUnit(locale, value, unit, decimals)

    fun range(steps: List<ThermalStep>, index: Int): String {
        val from = steps[index].celsius
        val next = steps.getOrNull(index + 1)?.celsius
        return when {
            from != null -> context.getString(R.string.thermal_from, temperature(from))
            next != null -> context.getString(R.string.thermal_below, temperature(next))
            else -> context.getString(R.string.thermal_never)
        }
    }

    fun limits(p: ThermalProfiles.Policy): List<Limits> =
        listOf(
            cpu(R.string.thermal_fastest_core, 7, 3187200, p.cpu7Trigger, p.cpu7Khz),
            cpu(R.string.thermal_performance_cores, 4, 2419200, p.cpu4Trigger, p.cpu4Khz),
            Limits(
                context.getString(R.string.thermal_graphics),
                GPU_MHZ[0],
                ThermalSteps.build(
                    p.gpuTrigger,
                    p.gpuState.map { GPU_MHZ.getOrElse(it) { GPU_MHZ.last() } },
                    GPU_MHZ[0],
                ),
            ),
        )

    private fun cpu(title: Int, core: Int, maxKhz: Int, trigger: IntArray, khz: IntArray): Limits {
        val node = "/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq"
        val full = (FileUtils.readOneLine(node)?.trim()?.toIntOrNull() ?: maxKhz) / 1000.0
        return Limits(
            context.getString(title),
            full,
            ThermalSteps.build(trigger, khz.map { it / 1000.0 }, full),
        )
    }

    /** One line for lists: the fastest core's speed on a cool phone and its first slowdown. */
    fun headline(p: ThermalProfiles.Policy): String {
        val steps = limits(p).first().steps
        val speed = speed(steps.first().limit)
        val slowdown = steps.getOrNull(1)?.celsius ?: return speed
        return context.getString(R.string.thermal_headline, speed, temperature(slowdown))
    }

    /** Controls the profile does not have are listed too: that is what sets some profiles apart. */
    fun effects(p: ThermalProfiles.Policy): List<Effect> {
        fun effect(title: Int, control: Int, celsius: Int?) =
            Effect(
                context.getString(title),
                if (p.hasControl(control) && celsius != null)
                    context.getString(R.string.thermal_from, temperature(celsius))
                else context.getString(R.string.thermal_never),
            )
        return listOf(
            effect(
                R.string.thermal_effect_charging,
                ThermalProfiles.CONTROL_BATTERY,
                p.batteryTrigger.firstOrNull(),
            ),
            effect(R.string.thermal_effect_brightness, ThermalProfiles.CONTROL_BACKLIGHT, 37),
            effect(R.string.thermal_effect_hbm, ThermalProfiles.CONTROL_HBM, 40),
            effect(R.string.thermal_effect_data, ThermalProfiles.CONTROL_MODEM, 48),
            effect(R.string.thermal_effect_cores, ThermalProfiles.CONTROL_HOTPLUG, 50),
        )
    }

    companion object {
        private const val TEMPERATURE = "/sys/class/thermal/thermal_message/board_sensor_temp"
        private val GPU_MHZ = doubleArrayOf(670.0, 587.0, 525.0, 490.0, 441.6, 400.0, 305.0)

        /** mi_thermald's own estimate, the same value the profiles are compared with. */
        fun currentTemperature(): Int? =
            FileUtils.readOneLine(TEMPERATURE)
                ?.trim()
                ?.toIntOrNull()
                ?.takeIf { it in 1_000..100_000 }
                ?.let { Math.round(it / 1000f) }
    }
}
