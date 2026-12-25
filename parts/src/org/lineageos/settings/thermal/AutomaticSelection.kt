/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

/** One app that can be seen right now. */
data class VisibleApp(
    val focused: Boolean = false,
    /** A small picture-in-picture window. */
    val floating: Boolean = false,
    /** The profile that the user gave this app, if any. */
    val chosen: Int? = null,
    val game: Boolean = false,
    /** An app that is made for taking pictures. */
    val cameraApp: Boolean = false,
    val usesCamera: Boolean = false,
    /** This app itself holds the call. A call of another app does not count. */
    val inCall: Boolean = false,
    val phoneApp: Boolean = false,
    val home: Boolean = false,
    val name: String = "",
) {
    /**
     * Applies what the user decided about this app: true or false for a situation, null to leave
     * it to Android. The camera and calls stay bound to what the app is doing.
     */
    fun adjusted(decided: (Situation) -> Boolean?): VisibleApp {
        val camera = decided(Situation.CAMERA) != false
        return copy(
            game = decided(Situation.GAME) ?: game,
            cameraApp = cameraApp && camera,
            usesCamera = usesCamera && camera,
            inCall = inCall && decided(Situation.CALL) != false,
            home = home && decided(Situation.HOME) != false,
        )
    }
}

/** What the phone is used for, with the profile that stock or we would pick for it. */
enum class Situation(val key: String, val sconfig: Int) {
    GAME("game", 20),
    CAMERA("camera", 12),
    CALL("call", 8),
    HOME("home", 30),
}

/**
 * Picks one profile for everything that is on the screen. The order matters: a call that runs next
 * to a game must not slow the game down, and a chat next to a game must not end the game's profile.
 */
object AutomaticSelection {
    /** Calls on speaker or headphones. The phone is not at the ear, and its apps are in use. */
    const val CALL_AWAY_FROM_EAR = 19

    data class Pick(
        /** Set if the user chose the profile, otherwise the situation decides. */
        val chosen: Int? = null,
        val situation: Situation? = null,
        val awayFromEar: Boolean = false,
        /** The app that decided, empty for a call while the screen is off. */
        val app: String = "",
    )

    fun pick(
        apps: List<VisibleApp>,
        screenOn: Boolean,
        callActive: Boolean,
        atEar: Boolean,
        automatic: Boolean = true,
    ): Pick {
        if (!screenOn)
            return if (automatic && callActive) Pick(situation = Situation.CALL) else Pick()

        val windows = apps.filter { !it.floating }
        val own = windows.firstOrNull { it.focused && it.chosen != null }
            ?: windows.firstOrNull { it.chosen != null }
        if (own != null) return Pick(chosen = own.chosen, app = own.name)
        if (!automatic) return Pick()

        fun by(app: VisibleApp, situation: Situation) =
            Pick(situation = situation, app = app.name)
        windows.firstOrNull { it.cameraApp }?.let { return by(it, Situation.CAMERA) }
        windows.firstOrNull { it.game }?.let { return by(it, Situation.GAME) }
        // Video calls keep the camera and the encoder busy for a long time.
        apps.firstOrNull { it.usesCamera }?.let { return by(it, Situation.CAMERA) }
        val caller = windows.firstOrNull { it.inCall }
        if (caller != null)
            return Pick(
                situation = Situation.CALL,
                awayFromEar = !caller.phoneApp && !atEar,
                app = caller.name,
            )
        windows.firstOrNull { it.home && it.focused }?.let {
            // At the ear the panel goes dark, but Android still counts the screen as on.
            return by(it, if (callActive && atEar) Situation.CALL else Situation.HOME)
        }
        return Pick()
    }

    /** What an app gets by itself, for the app list. Calls depend on the moment. */
    fun usual(app: VisibleApp): Situation? =
        when {
            app.cameraApp -> Situation.CAMERA
            app.game -> Situation.GAME
            app.home -> Situation.HOME
            else -> null
        }
}
