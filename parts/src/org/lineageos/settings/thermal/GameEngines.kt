/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

/** Recognizes games that carry no category, such as games that were not installed by a store. */
object GameEngines {
    private val NAMES =
        setOf(
            "libunity.so",
            "libUE4.so",
            "libUnreal.so",
            "libgodot_android.so",
            "libgdx.so",
            "libyoyo.so",
            "libminecraftpe.so",
        )

    /** [entries] are the file names inside an APK. */
    fun isIn(entries: Sequence<String>): Boolean =
        entries.any {
            val name = it.substringAfterLast('/')
            it.startsWith("lib/") && (name in NAMES || name.startsWith("libcocos2d"))
        }
}
