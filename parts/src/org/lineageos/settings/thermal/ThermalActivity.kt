/*
 * Copyright (C) 2020-2022 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.lineageos.settings.thermal

import android.content.Intent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.compose.*

class ThermalActivity : PartsActivity() {
    @Composable
    override fun Content() {
        val utils = remember { ThermalUtils(this) }
        var revision by remember { mutableIntStateOf(0) }
        var selectedPackage by rememberSaveable { mutableStateOf("") }
        var selectedLabel by rememberSaveable { mutableStateOf("") }
        var selectedSituation by rememberSaveable { mutableStateOf("") }
        // The hottest profile: confirm the exact app before saving it.
        var pendingPackage by rememberSaveable { mutableStateOf("") }
        var pendingLabel by rememberSaveable { mutableStateOf("") }
        var pendingState by rememberSaveable { mutableIntStateOf(0) }
        var pendingBase by rememberSaveable { mutableIntStateOf(-1) }
        var pendingSituation by rememberSaveable { mutableStateOf("") }
        fun setBase(sconfig: Int) {
            if (!utils.setBaseSconfig(sconfig))
                Toast.makeText(this, R.string.parts_apply_failed, Toast.LENGTH_SHORT).show()
            revision++
        }
        OnResume { revision++ }
        val region = remember(revision) { ThermalUtils.getSelectedRegion() }
        val profiles = ThermalProfiles.getChoices(region)
        val details = remember(resources.configuration) { ThermalDetails(this) }
        val apps = rememberLauncherApps()
        PageStack(
            // A package name has no colon.
            selectedPackage.ifEmpty { selectedSituation.ifEmpty { null }?.let { ":$it" } },
            {
                selectedPackage = ""
                selectedSituation = ""
                revision++
            },
            { page ->
                val situation = Situation.entries.firstOrNull { ":${it.key}" == page }
                if (situation == null) TouchScreen(page, selectedLabel) { selectedPackage = "" }
                else
                    SituationAppsPage(situation, utils, region, apps) {
                        selectedSituation = ""
                        revision++
                    }
            },
        ) {
            val choices =
                listOf("0" to stringResource(R.string.thermal_system_default)) +
                    profiles.map { it.storageState.toString() to stringResource(it.titleRes) }
            val descriptions =
                mapOf(
                    "0" to
                        stringResource(
                            ThermalProfiles.findBySconfig(region, utils.getBaseSconfig())?.titleRes
                                ?: R.string.thermal_normal
                        )
                ) + profiles.associate { it.storageState.toString() to details.headline(it.policy) }
            AppListPage(
                stringResource(R.string.thermal_title),
                { finish() },
                apps,
                actions = {
                    IconButton(
                        shapes = IconButtonDefaults.shapes(),
                        onClick = {
                            startActivity(
                                Intent(this@ThermalActivity, ThermalInfoActivity::class.java)
                            )
                        }
                    ) {
                        Icon(PartsIcons.Info, stringResource(R.string.thermal_info_title))
                    }
                },
                header = {
                    Column {
                        ThermalStatusCard(region, details)
                        val automatic = remember(revision) { utils.isAutomaticEnabled() }
                        ToggleCard(
                            stringResource(R.string.thermal_automatic_title),
                            stringResource(
                                if (automatic && utils.getBaseSconfig() != 0)
                                    R.string.thermal_automatic_paused
                                else R.string.thermal_automatic_summary
                            ),
                            automatic,
                        ) {
                            utils.setAutomaticEnabled(it)
                            revision++
                        }
                        Unfold(automatic && utils.getBaseSconfig() == 0) {
                            Spacer(Modifier.height(2.dp))
                            Situation.entries.forEachIndexed { index, situation ->
                                PreferenceRow(index, Situation.entries.size) {
                                    SituationCard(
                                        utils,
                                        region,
                                        situation,
                                        revision,
                                        details,
                                        { selectedSituation = situation.key },
                                    ) { sconfig ->
                                        if (sconfig == ThermalProfiles.NO_LIMITS)
                                            pendingSituation = situation.key
                                        else {
                                            utils.setSituationSconfig(situation, sconfig)
                                            revision++
                                        }
                                    }
                                }
                            }
                        }
                        RecentCard(region, apps)
                        Spacer(Modifier.height(16.dp))
                    }
                    ChoiceCard(
                        stringResource(R.string.thermal_system_profile_title),
                        utils.getBaseSconfig().toString(),
                        profiles.map {
                            it.sconfig.toString() to stringResource(it.titleRes)
                        },
                        descriptions =
                            profiles.associate {
                                it.sconfig.toString() to details.headline(it.policy)
                            },
                        choiceIcon = { id, selected ->
                            profiles
                                .firstOrNull { it.sconfig.toString() == id }
                                ?.let {
                                    ThermalProfileIcon(
                                        it.iconRes,
                                        compact = true,
                                        selected = selected,
                                    )
                                }
                        },
                    ) {
                        val chosen = it.toInt()
                        if (ThermalProfiles.isHot(profiles.firstOrNull { p -> p.sconfig == chosen }))
                            pendingBase = chosen
                        else setBase(chosen)
                    }
                    Spacer(Modifier.height(16.dp))
                },
            ) { app ->
                val state =
                    remember(app.packageName, revision) {
                        utils.getStateForPackage(app.packageName)
                    }
                val automatic =
                    remember(app.packageName, revision) {
                        utils.getAutomaticProfile(app.packageName)
                    }
                AppChoiceCard(
                    app,
                    state.toString(),
                    choices,
                    descriptions =
                        if (automatic == null) descriptions
                        else descriptions + ("0" to stringResource(automatic.titleRes)),
                    // Name the profile the app really gets, not only that it is inherited.
                    valueText =
                        automatic
                            ?.takeIf { state == 0 }
                            ?.let {
                                stringResource(R.string.thermal_system_default) +
                                    "\n" +
                                    stringResource(it.titleRes)
                            },
                    choiceIcon = { id, selected ->
                        val chosen = profiles.firstOrNull { it.storageState.toString() == id }
                        val inherited =
                            automatic
                                ?: profiles.firstOrNull { it.sconfig == utils.getBaseSconfig() }
                        ThermalProfileIcon(
                            (chosen ?: inherited)?.iconRes ?: R.drawable.ic_thermal_default,
                            compact = true,
                            selected = selected,
                        )
                    },
                    trailing = {
                        VerticalDivider(Modifier.height(40.dp))
                        IconButton(
                            shapes = IconButtonDefaults.shapes(),
                            onClick = {
                                selectedPackage = app.packageName
                                selectedLabel = app.label + " · " + app.packageName
                            }
                        ) {
                            Icon(
                                PartsIcons.Tune,
                                stringResource(R.string.touch_controls_screen_title) +
                                    " · " +
                                    app.label,
                            )
                        }
                    },
                ) {
                    val chosen = it.toInt()
                    val profile = profiles.firstOrNull { p -> p.storageState == chosen }
                    if (ThermalProfiles.isHot(profile)) {
                        pendingPackage = app.packageName
                        pendingLabel = app.label
                        pendingState = chosen
                    } else {
                        utils.writePackage(app.packageName, chosen)
                        revision++
                    }
                }
            }
        }
        if (pendingPackage.isNotEmpty())
            HotProfileDialog(
                profiles.firstOrNull { it.storageState == pendingState },
                stringResource(R.string.thermal_hot_confirm_summary, pendingLabel, pendingPackage),
                { pendingPackage = "" },
            ) {
                utils.writePackage(pendingPackage, pendingState)
                pendingPackage = ""
                revision++
            }
        Situation.entries
            .firstOrNull { it.key == pendingSituation }
            ?.let { situation ->
                val profile = profiles.firstOrNull { it.sconfig == ThermalProfiles.NO_LIMITS }
                HotProfileDialog(
                    profile,
                    stringResource(situation.title) +
                        "\n\n" +
                        profile
                            ?.let {
                                stringResource(it.summaryRes) + "\n\n" + details.headline(it.policy)
                            }
                            .orEmpty(),
                    { pendingSituation = "" },
                ) {
                    utils.setSituationSconfig(situation, ThermalProfiles.NO_LIMITS)
                    pendingSituation = ""
                    revision++
                }
            }
        if (pendingBase >= 0) {
            val profile = profiles.firstOrNull { it.sconfig == pendingBase }
            HotProfileDialog(
                profile,
                profile
                    ?.let { stringResource(it.summaryRes) + "\n\n" + details.headline(it.policy) }
                    .orEmpty(),
                { pendingBase = -1 },
            ) {
                setBase(pendingBase)
                pendingBase = -1
            }
        }
    }

    /** Shows which app really got which profile, because the profile changes on this page. */
    @Composable
    private fun RecentCard(region: Int, apps: List<PartsApp>?) {
        val recent = rememberPolled(emptyList(), 2_000) { ThermalUtils.recent.list() }
        if (recent.isEmpty()) return
        val lines =
            recent.map { entry ->
                val name =
                    if (entry.app.isEmpty()) stringResource(R.string.thermal_situation_calls)
                    else apps?.firstOrNull { it.packageName == entry.app }?.label ?: entry.app
                val profile =
                    ThermalProfiles.findBySconfig(region, entry.sconfig)
                        ?.let { stringResource(it.titleRes) }
                        .orEmpty()
                val time =
                    DateUtils.getRelativeTimeSpanString(
                        entry.time,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                    )
                "$name · $profile · $time"
            }
        Spacer(Modifier.height(16.dp))
        InfoCard(stringResource(R.string.thermal_recent_title), lines.joinToString("\n"))
    }

    @Composable
    private fun SituationCard(
        utils: ThermalUtils,
        region: Int,
        situation: Situation,
        revision: Int,
        details: ThermalDetails,
        openApps: () -> Unit,
        change: (Int) -> Unit,
    ) {
        val current = remember(situation, revision) { utils.getSituationSconfig(situation) }
        // The profiles made for calls and the camera are only offered where they belong.
        val choices =
            remember(region, situation) {
                (listOfNotNull(ThermalProfiles.findBySconfig(region, situation.sconfig)) +
                        ThermalProfiles.getChoices(region))
                    .distinctBy { it.sconfig }
            }
        ChoiceCard(
            stringResource(situation.title),
            current.toString(),
            choices.map { it.sconfig.toString() to stringResource(it.titleRes) },
            descriptions =
                choices.associate { it.sconfig.toString() to details.headline(it.policy) },
            showDescription = false,
            trailing = {
                VerticalDivider(Modifier.height(40.dp))
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = openApps) {
                    Icon(
                        PartsIcons.Tune,
                        stringResource(R.string.thermal_apps_title) +
                            " · " +
                            stringResource(situation.title),
                    )
                }
            },
            choiceIcon = { id, selected ->
                choices
                    .firstOrNull { it.sconfig.toString() == id }
                    ?.let { ThermalProfileIcon(it.iconRes, compact = true, selected = selected) }
            },
        ) {
            change(it.toInt())
        }
    }

    @Composable
    private fun HotProfileDialog(
        profile: ThermalProfiles.Profile?,
        text: String,
        dismiss: () -> Unit,
        confirm: () -> Unit,
    ) {
        AlertDialog(
            onDismissRequest = dismiss,
            title = {
                Text(
                    stringResource(
                        R.string.thermal_hot_confirm_title,
                        profile?.let { stringResource(it.titleRes) }.orEmpty(),
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = { Text(text) },
            confirmButton = {
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = confirm,
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = dismiss,
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}
