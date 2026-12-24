/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

/** The last apps that got a profile of their own. Kept in memory only. */
class RecentProfiles(private val limit: Int = 5) {
    data class Entry(
        /** Empty for a call while the screen is off. */
        val app: String,
        val sconfig: Int,
        val time: Long,
    )

    private val entries = ArrayList<Entry>()

    @Synchronized
    fun add(app: String, sconfig: Int, time: Long) {
        entries.removeAll { it.app == app }
        entries.add(0, Entry(app, sconfig, time))
        while (entries.size > limit) entries.removeAt(entries.lastIndex)
    }

    @Synchronized fun list(): List<Entry> = entries.toList()
}
