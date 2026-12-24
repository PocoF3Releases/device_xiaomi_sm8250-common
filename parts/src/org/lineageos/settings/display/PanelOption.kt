/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.display

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import org.lineageos.settings.utils.FileUtils
import org.lineageos.settings.utils.PartsPreferences

/**
 * What the display may do on its own. The kernel starts with everything on, a panel without
 * high brightness mode in its brightness range does not accept a change.
 */
enum class PanelOption(node: String) {
    /** High brightness mode when automatic brightness asks for it in sunlight. */
    SUNLIGHT("auto_hbm"),
    /** The brightness limit of the thermal daemon. */
    HEAT_DIMMING("thermal_dimming"),
    /** The thermal daemon turns off high brightness mode. */
    HEAT_HBM_LIMIT("thermal_hbm_limit");

    val path = "/sys/devices/platform/soc/soc:qcom,dsi-display-primary/$node"
    private val key = "display_$node"

    fun isSupported() = FileUtils.isFileWritable(path)

    fun isEnabled() = FileUtils.readOneLine(path) == "1"

    fun set(context: Context, enabled: Boolean): Boolean {
        if (!isSupported() || !FileUtils.writeLine(path, if (enabled) "1" else "0")) return false
        PartsPreferences.getDefaultSharedPreferences(context).edit { putBoolean(key, enabled) }
        return true
    }

    private fun restore(context: Context) {
        // Only a choice of the user differs from what the kernel starts with.
        if (PartsPreferences.getDefaultSharedPreferences(context).getBoolean(key, true)) return
        if (isSupported() && !FileUtils.writeLine(path, "0"))
            Log.w("PanelOption", "Cannot restore $key")
    }

    companion object {
        fun restoreAll(context: Context) = values().forEach { it.restore(context) }
    }
}
