/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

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
        PerAppProfiles.forget(context, pkg)
    }
}
