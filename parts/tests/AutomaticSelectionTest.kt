/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tests

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.lineageos.settings.thermal.AutomaticSelection
import org.lineageos.settings.thermal.AutomaticSelection.Pick
import org.lineageos.settings.thermal.GameEngines
import org.lineageos.settings.thermal.RecentProfiles
import org.lineageos.settings.thermal.Situation
import org.lineageos.settings.thermal.VisibleApp

class AutomaticSelectionTest {
    private val game = VisibleApp(game = true)
    private val chat = VisibleApp()
    private val home = VisibleApp(home = true)

    private fun pick(
        vararg apps: VisibleApp,
        screenOn: Boolean = true,
        call: Boolean = apps.any { it.inCall },
        atEar: Boolean = false,
        automatic: Boolean = true,
    ) = AutomaticSelection.pick(apps.toList(), screenOn, call, atEar, automatic)

    private fun focus(app: VisibleApp) = app.copy(focused = true)

    @Test
    fun ordinaryAppsKeepTheSystemProfile() {
        assertEquals(Pick(), pick(focus(chat)))
        assertEquals(Pick(), pick())
    }

    @Test
    fun eachSituationHasItsProfile() {
        assertEquals(Situation.GAME, pick(focus(game)).situation)
        assertEquals(Situation.CAMERA, pick(focus(VisibleApp(cameraApp = true))).situation)
        assertEquals(Situation.HOME, pick(focus(home)).situation)
        assertEquals(
            Pick(situation = Situation.CALL),
            pick(focus(VisibleApp(inCall = true, phoneApp = true))),
        )
    }

    @Test
    fun anyAppThatOpensTheCameraCounts() {
        assertEquals(Situation.CAMERA, pick(focus(chat.copy(usesCamera = true))).situation)
    }

    @Test
    fun aCallDoesNotSlowTheGameDown() {
        // Phone call or voice chat of another app: the call has no window.
        assertEquals(Situation.GAME, pick(focus(game), call = true).situation)
        assertEquals(Situation.GAME, pick(focus(game), call = true, atEar = true).situation)
        // The voice chat of the game itself.
        assertEquals(Situation.GAME, pick(focus(game.copy(inCall = true))).situation)
        // The call as a small window or next to the game.
        val caller = chat.copy(inCall = true, usesCamera = true)
        assertEquals(Situation.GAME, pick(focus(game), caller.copy(floating = true)).situation)
        assertEquals(Situation.GAME, pick(focus(caller), game).situation)
    }

    @Test
    fun theCallScreenGetsTheCallProfileWhileTheGameIsHidden() {
        assertEquals(
            Situation.CALL,
            pick(focus(VisibleApp(inCall = true, phoneApp = true))).situation,
        )
    }

    @Test
    fun otherAppsStayFastDuringACall() {
        assertEquals(Pick(), pick(focus(chat), call = true))
        assertEquals(Situation.HOME, pick(focus(home), call = true).situation)
    }

    @Test
    fun internetCallsDependOnTheEar() {
        val caller = focus(chat.copy(inCall = true))
        assertFalse(pick(caller, atEar = true).awayFromEar)
        assertTrue(pick(caller, atEar = false).awayFromEar)
        assertEquals(Situation.CALL, pick(caller).situation)
    }

    @Test
    fun aDarkScreenDuringACallIsAPhoneAtTheEar() {
        assertEquals(Situation.CALL, pick(screenOn = false, call = true).situation)
        assertEquals(Pick(), pick(screenOn = false, call = false))
        assertEquals(Pick(), pick(screenOn = false, call = true, automatic = false))
    }

    @Test
    fun theHomeScreenDoesNotSpeedUpACallAtTheEar() {
        assertEquals(Situation.CALL, pick(focus(home), call = true, atEar = true).situation)
        assertEquals(Situation.HOME, pick(focus(home), call = true, atEar = false).situation)
    }

    @Test
    fun videoCallsUseTheCameraProfile() {
        val caller = chat.copy(inCall = true, usesCamera = true)
        assertEquals(Situation.CAMERA, pick(focus(caller)).situation)
        // Also when it continues in a small window.
        assertEquals(
            Situation.CAMERA,
            pick(focus(home), caller.copy(floating = true)).situation,
        )
    }

    @Test
    fun gamesMayUseTheCameraAndCameraAppsMayCallThemselvesGames() {
        assertEquals(Situation.GAME, pick(focus(game.copy(usesCamera = true))).situation)
        assertEquals(
            Situation.CAMERA,
            pick(focus(game.copy(usesCamera = true, cameraApp = true))).situation,
        )
    }

    @Test
    fun aGameInSplitScreenKeepsItsProfile() {
        assertEquals(Situation.GAME, pick(focus(chat), game).situation)
        assertNull(pick(focus(chat), game.copy(floating = true)).situation)
    }

    @Test
    fun ownChoicesComeFirst() {
        assertEquals(Pick(chosen = 10), pick(focus(game.copy(chosen = 10)), call = true))
        assertEquals(Pick(chosen = 10), pick(focus(chat), game.copy(chosen = 10)))
        assertEquals(Pick(chosen = 19), pick(focus(chat.copy(chosen = 19)), game.copy(chosen = 10)))
        assertEquals(
            Pick(chosen = 10),
            pick(focus(game.copy(chosen = 10)), automatic = false),
        )
        // A small video window does not decide for the app behind it.
        assertEquals(
            Situation.GAME,
            pick(focus(game), chat.copy(chosen = 19, floating = true)).situation,
        )
    }

    @Test
    fun automaticProfilesCanBeTurnedOff() {
        assertEquals(Pick(), pick(focus(game), automatic = false))
    }

    @Test
    fun theUserDecidesWhichAppsTakePart() {
        val off = { situation: Situation -> { it: Situation -> if (it == situation) false else null } }
        val on = { it: Situation -> if (it == Situation.GAME) true else null }
        assertEquals(Situation.GAME, pick(focus(chat.adjusted(on))).situation)
        assertNull(pick(focus(game.adjusted(off(Situation.GAME)))).situation)
        assertNull(pick(focus(home.adjusted(off(Situation.HOME)))).situation)
        val caller = chat.copy(inCall = true, usesCamera = true)
        assertEquals(
            Situation.CALL,
            pick(focus(caller.adjusted(off(Situation.CAMERA)))).situation,
        )
        assertEquals(Situation.CAMERA, pick(focus(caller.adjusted(off(Situation.CALL)))).situation)
        // Nothing decided changes nothing.
        assertEquals(caller, caller.adjusted { null })
    }

    @Test
    fun theDecidingAppIsNamed() {
        val quake = game.copy(name = "quake")
        val phone = VisibleApp(name = "phone", inCall = true, phoneApp = true)
        assertEquals("quake", pick(focus(phone), quake).app)
        assertEquals("phone", pick(focus(phone)).app)
        assertEquals("", pick(screenOn = false, call = true).app)
    }

    @Test
    fun recentProfilesListEachAppOnce() {
        val recent = RecentProfiles(limit = 2)
        recent.add("a", 20, 1)
        recent.add("b", 30, 2)
        recent.add("a", 10, 3)
        assertEquals(listOf("a" to 10, "b" to 30), recent.list().map { it.app to it.sconfig })
        recent.add("c", 8, 4)
        assertEquals(listOf("c", "a"), recent.list().map { it.app })
    }

    @Test
    fun gameEnginesAreFoundInTheLibraryFolder() {
        assertTrue(GameEngines.isIn(sequenceOf("classes.dex", "lib/arm64-v8a/libunity.so")))
        assertTrue(GameEngines.isIn(sequenceOf("lib/arm64-v8a/libcocos2djs.so")))
        assertFalse(GameEngines.isIn(sequenceOf("assets/libunity.so", "lib/arm64-v8a/libfoo.so")))
    }
}
