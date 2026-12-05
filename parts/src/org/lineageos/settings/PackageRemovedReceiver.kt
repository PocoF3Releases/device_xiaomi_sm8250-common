/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.lineageos.settings.refreshrate.RefreshUtils
import org.lineageos.settings.thermal.AliothTouchProfile
import org.lineageos.settings.thermal.ThermalUtils
import org.lineageos.settings.utils.PartsPreferences

/**
 * Per-app thermal, refresh rate and touch profiles are keyed by package name. Drop them when
 * the package is fully removed, so a later app reusing the name, possibly from another signer,
 * does not inherit them. Updates keep the profiles because they do not send this broadcast.
 */
class PackageRemovedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_PACKAGE_FULLY_REMOVED) return
        val pkg = intent.data?.schemeSpecificPart ?: return
        if (pkg.isEmpty()) return
        val app = context.applicationContext
        val thermal = ThermalUtils(app)
        if (thermal.getStateForPackage(pkg) != ThermalUtils.STATE_DEFAULT)
            thermal.writePackage(pkg, ThermalUtils.STATE_DEFAULT)
        val refresh = RefreshUtils(app)
        if (refresh.getStateForPackage(pkg) != RefreshUtils.STATE_DEFAULT)
            refresh.writePackage(pkg, RefreshUtils.STATE_DEFAULT)
        val prefs = PartsPreferences.getDefaultSharedPreferences(app)
        val keys =
            listOf(pkg) +
                listOf("touch_aim", "touch_stability", "touch_expert").map {
                    AliothTouchProfile.key(pkg, it)
                }
        if (keys.any { prefs.contains(it) }) {
            prefs.edit().apply { keys.forEach { remove(it) } }.apply()
            ThermalUtils.startService(app)
        }
    }
}
