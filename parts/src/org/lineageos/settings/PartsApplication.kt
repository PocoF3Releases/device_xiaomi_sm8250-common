/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings

import android.app.Application
import android.os.UserHandle
import android.util.Log
import org.lineageos.settings.misound.MiSoundUtils

class PartsApplication : Application() {
    internal val miSound by lazy { MiSoundUtils(this) }

    override fun onCreate() {
        super.onCreate()
        try {
            // One sound effect for the phone: a work profile must not take it over.
            if (UserHandle.myUserId() == UserHandle.USER_SYSTEM) MiSoundUtils.getInstance(this)
        } catch (error: RuntimeException) {
            Log.w("XiaomiParts", "Cannot initialize MiSound", error)
        }
    }
}
