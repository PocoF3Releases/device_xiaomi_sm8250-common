/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

/** Moves apps from the profiles that were removed to the closest one that is left. */
object ProfileMigration {
    // Storage states: conservative, camera, calls and video ran at the speeds of the cool profile,
    // the "performance" variants without the limit on a cool phone, gaming boost close to no limits.
    private val MOVED =
        mapOf(2 to 7, 3 to 7, 4 to 7, 6 to 7, 10 to 9, 11 to 9, 12 to 9, 5 to 1)

    /** Entry n holds the apps of storage state n + 1 as "name=app,app,". */
    fun migrate(modes: List<String>): List<String> {
        val apps = modes.map { it.substringAfter('=').split(',').filter(String::isNotEmpty) }
        if (MOVED.keys.none { apps.getOrNull(it - 1)?.isNotEmpty() == true }) return modes
        return modes.mapIndexed { index, mode ->
            val state = index + 1
            val list =
                if (state in MOVED) emptyList()
                else apps[index] + MOVED.filterValues { it == state }.keys.flatMap { apps[it - 1] }
            mode.substringBefore('=') + "=" + list.distinct().joinToString("") { "$it," }
        }
    }
}
