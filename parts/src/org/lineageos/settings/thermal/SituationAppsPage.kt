/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.compose.AppListPage
import org.lineageos.settings.compose.AppToggleCard
import org.lineageos.settings.compose.InfoCard
import org.lineageos.settings.compose.PartsApp

/** Which apps get the profile of [situation]. */
@Composable
internal fun SituationAppsPage(
    situation: Situation,
    utils: ThermalUtils,
    region: Int,
    launcherApps: List<PartsApp>?,
    back: () -> Unit,
) {
    var revision by remember { mutableIntStateOf(0) }
    // What Android says about each app. The user's choices come first, then the apps that take
    // part. The order stays while switches are used.
    val found by
        produceState<Pair<List<PartsApp>, Map<String, Boolean>>?>(null, launcherApps, situation) {
            val apps = launcherApps ?: return@produceState
            value =
                withContext(Dispatchers.IO) {
                    val usual = utils.getSituationApps(situation, apps.map { it.packageName })
                    apps
                        .filter { it.packageName in usual }
                        .sortedBy {
                            val byItself = usual[it.packageName]!!
                            val member = utils.isInSituation(situation, it.packageName, byItself)
                            if (member != byItself) 0 else if (member) 1 else 2
                        } to usual
                }
        }
    AppListPage(
        stringResource(situation.title),
        back,
        found?.first,
        header = {
            Column {
                InfoCard(stringResource(R.string.thermal_apps_title), stringResource(situation.about))
                Spacer(Modifier.height(16.dp))
            }
        },
    ) { app ->
        val usual = found?.second?.get(app.packageName) ?: false
        val member =
            remember(app.packageName, revision, usual) {
                utils.isInSituation(situation, app.packageName, usual)
            }
        val own =
            remember(app.packageName, revision) {
                ThermalProfiles.findByStorageState(
                    region,
                    utils.getStateForPackage(app.packageName),
                )
            }
        AppToggleCard(
            app,
            when {
                own != null ->
                    stringResource(R.string.thermal_app_own_profile, stringResource(own.titleRes))
                member != usual -> stringResource(R.string.thermal_app_your_choice)
                member -> stringResource(R.string.thermal_app_recognized)
                else -> ""
            },
            member,
        ) {
            utils.setInSituation(situation, app.packageName, it, usual)
            revision++
        }
    }
}

internal val Situation.title
    get() =
        when (this) {
            Situation.GAME -> R.string.thermal_situation_games
            Situation.CAMERA -> R.string.thermal_situation_camera
            Situation.CALL -> R.string.thermal_situation_calls
            Situation.HOME -> R.string.thermal_situation_home
        }

private val Situation.about
    get() =
        when (this) {
            Situation.GAME -> R.string.thermal_apps_games
            Situation.CAMERA -> R.string.thermal_apps_camera
            Situation.CALL -> R.string.thermal_apps_calls
            Situation.HOME -> R.string.thermal_apps_home
        }
