/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.util.Log
import androidx.core.content.edit
import java.security.MessageDigest
import org.lineageos.settings.refreshrate.RefreshUtils
import org.lineageos.settings.thermal.AliothTouchProfile
import org.lineageos.settings.thermal.Situation
import org.lineageos.settings.thermal.ThermalUtils
import org.lineageos.settings.utils.PartsPreferences

/**
 * Per-app thermal, refresh rate and touch profiles are stored by package name. Each saved profile
 * is also bound to the app's signer, and is applied only while the installed package is still
 * signed by it. One signer record covers all three categories: before a save, profiles left from
 * a different signer are dropped, so a new save never adopts them. Apps with multiple signers
 * must match the complete signer set; a single signer may rotate within its signing history.
 *
 * Records saved before signer binding existed carry no signer, so their original signer cannot be
 * proved. They are bound to the signer installed when they are first applied or edited (trust on
 * first use), because they were created by the user and are removed on uninstall since then.
 */
object PerAppProfiles {
    private const val TAG = "PerAppProfiles"
    private const val SIGNER = "profile_signer:"
    private val TOUCH_KEYS = listOf("touch_aim", "touch_stability", "touch_expert")

    private class Signers(val multiple: Boolean, val current: String, val history: Set<String>)

    private fun digest(cert: Signature): String =
        MessageDigest.getInstance("SHA-256").digest(cert.toByteArray()).joinToString("") {
            "%02x".format(it)
        }

    /**
     * The installed signer identity: for multiple signers the complete sorted set, otherwise
     * the current certificate plus its rotation history. Null when the package is not installed.
     */
    private fun signers(context: Context, pkg: String): Signers? {
        val info =
            try {
                context.packageManager.getPackageInfo(
                    pkg,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_SIGNING_CERTIFICATES.toLong()
                    ),
                )
            } catch (_: PackageManager.NameNotFoundException) {
                return null
            }
        val signing = info.signingInfo ?: return null
        if (signing.hasMultipleSigners()) {
            val all = signing.apkContentsSigners?.map(::digest)?.sorted() ?: return null
            if (all.isEmpty()) return null
            return Signers(true, all.joinToString(","), emptySet())
        }
        val history = signing.signingCertificateHistory?.map(::digest) ?: return null
        val current = history.lastOrNull() ?: return null
        return Signers(false, current, history.toSet())
    }

    /**
     * Whether [stored] names the installed signer. Multiple signers must match as a complete
     * set; a single signer may also have rotated from [stored] to its current certificate.
     */
    private fun matches(stored: String, installed: Signers): Boolean =
        stored == installed.current ||
            (!installed.multiple && !stored.contains(',') && stored in installed.history)

    /**
     * Called before the user saves a profile for [pkg]. Profiles of the package saved for a
     * different signer are removed first, so the new binding never adopts them, then the
     * installed signer is recorded.
     */
    @JvmStatic
    fun bind(context: Context, pkg: String) {
        if (pkg.isEmpty()) return
        val app = context.applicationContext
        val installed = signers(app, pkg) ?: return
        val prefs = PartsPreferences.getDefaultSharedPreferences(app)
        val stored = prefs.getString(SIGNER + pkg, null)
        if (stored != null && !matches(stored, installed)) {
            Log.w(TAG, "Signer of $pkg changed; dropping its previous per-app profiles")
            forget(app, pkg)
        }
        prefs.edit { putString(SIGNER + pkg, installed.current) }
    }

    /**
     * Returns whether a stored profile for [pkg] may be applied. A profile whose signer no longer
     * matches is removed. Legacy records saved before signer binding cannot prove their
     * original signer; they are bound to the signer installed when first applied (trust on
     * first use), because they were saved by the user and removed on uninstall since then.
     */
    @JvmStatic
    fun trusted(context: Context, pkg: String): Boolean {
        if (pkg.isEmpty()) return true
        val app = context.applicationContext
        val prefs = PartsPreferences.getDefaultSharedPreferences(app)
        val stored = prefs.getString(SIGNER + pkg, null)
        if (stored == null && !hasProfile(app, pkg)) return true
        val installed = signers(app, pkg) ?: return false
        if (stored == null) {
            Log.i(TAG, "Binding legacy profile of $pkg to its installed signer")
            prefs.edit { putString(SIGNER + pkg, installed.current) }
            return true
        }
        if (matches(stored, installed)) {
            if (stored != installed.current)
                prefs.edit { putString(SIGNER + pkg, installed.current) }
            return true
        }
        Log.w(TAG, "Signer of $pkg changed; dropping its per-app profiles")
        forget(app, pkg)
        return false
    }

    private fun hasProfile(context: Context, pkg: String): Boolean {
        val prefs = PartsPreferences.getDefaultSharedPreferences(context)
        return ThermalUtils(context).getStateForPackage(pkg) != ThermalUtils.STATE_DEFAULT ||
            RefreshUtils(context).getStateForPackage(pkg) != RefreshUtils.STATE_DEFAULT ||
            (listOf(pkg) + TOUCH_KEYS.map { AliothTouchProfile.key(pkg, it) }).any {
                prefs.contains(it)
            }
    }

    /** Removes every per-app profile of [pkg] and its signer binding. */
    @JvmStatic
    fun forget(context: Context, pkg: String) {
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
            listOf(pkg, SIGNER + pkg) +
                TOUCH_KEYS.map { AliothTouchProfile.key(pkg, it) } +
                Situation.entries.map { ThermalUtils.situationKey(it, pkg) }
        if (keys.any { prefs.contains(it) }) {
            prefs.edit { keys.forEach { remove(it) } }
            ThermalUtils.startService(app)
        }
    }
}
