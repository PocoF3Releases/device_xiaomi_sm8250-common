/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings

import android.content.Context

// Signer binding needs PackageManager signatures; the host tests treat every package as trusted.
object PerAppProfiles {
    fun bind(context: Context, pkg: String) {}

    fun trusted(context: Context, pkg: String) = true
}
