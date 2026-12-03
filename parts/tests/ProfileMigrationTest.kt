/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import org.junit.Assert.assertEquals
import org.junit.Test
import org.lineageos.settings.thermal.ProfileMigration

class ProfileMigrationTest {
    private fun modes(vararg apps: Pair<Int, String>) =
        List(13) { index -> "p${index + 1}=" + (apps.toMap()[index + 1] ?: "") }

    @Test
    fun removedProfilesMoveToTheClosestOne() {
        assertEquals(
            modes(1 to "limits,boost,", 7 to "maps,quiet,video,", 9 to "fast,fastvideo,", 13 to "a,"),
            ProfileMigration.migrate(
                modes(
                    1 to "limits,",
                    2 to "quiet,",
                    5 to "boost,",
                    6 to "video,",
                    7 to "maps,",
                    9 to "fast,",
                    12 to "fastvideo,",
                    13 to "a,",
                )
            ),
        )
    }

    @Test
    fun remainingProfilesAreNotTouched() {
        val current = modes(1 to "limits,", 7 to "maps,", 8 to "game,", 9 to "fast,", 13 to "a,")
        assertEquals(current, ProfileMigration.migrate(current))
    }
}
