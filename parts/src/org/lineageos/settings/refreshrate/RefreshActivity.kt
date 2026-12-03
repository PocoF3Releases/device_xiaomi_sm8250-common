/*
 * Copyright (C) 2020 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.refreshrate

import android.icu.util.MeasureUnit
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import org.lineageos.settings.R
import org.lineageos.settings.compose.*
import org.lineageos.settings.compose.HeroCard
import org.lineageos.settings.compose.formatUnit
import org.lineageos.settings.compose.rememberPolled

class RefreshActivity : PartsActivity() {
    @Composable
    override fun Content() {
        val utils = remember { RefreshUtils(this) }
        var revision by remember { mutableIntStateOf(0) }
        OnResume { revision++ }
        val choices =
            listOf(
                "0" to stringResource(R.string.refresh_default),
                "1" to stringResource(R.string.refresh_standard),
                "2" to stringResource(R.string.refresh_extreme),
            )
        val rate = rememberPolled(display.refreshRate, 250) { display.refreshRate }
        AppListPage(
            stringResource(R.string.refresh_title),
            { finish() },
            rememberLauncherApps(),
            header = {
                HeroCard(
                    stringResource(R.string.refresh_rate_tile_title),
                    formatUnit(
                        resources.configuration.locales[0],
                        rate.roundToInt(),
                        MeasureUnit.HERTZ,
                    ),
                )
            },
        ) { app ->
            val value =
                remember(app.packageName, revision) {
                    utils.getStateForPackage(app.packageName).toString()
                }
            AppChoiceCard(
                app,
                value,
                choices,
                choiceIcon = { id, selected ->
                    ChoiceIcon(
                        when (id) {
                            "1" -> RefreshIcons.standard
                            "2" -> DialogSymbols.speed
                            else -> DialogSymbols.settings
                        },
                        selected,
                    )
                },
            ) {
                utils.writePackage(app.packageName, it.toInt())
                revision++
            }
        }
    }
}
