/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.thermal

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.lineageos.settings.R
import org.lineageos.settings.compose.HeroCard
import org.lineageos.settings.compose.rememberPolled

/** The temperature that mi_thermald works with, and the profile that is active right now. */
@Composable
internal fun ThermalStatusCard(region: Int, details: ThermalDetails) {
    // The profile follows the foreground app a moment after this page is opened.
    val (sconfig, temperature) =
        rememberPolled<Pair<Int?, Int?>>(null to null, 2_000) {
            ThermalUtils.getCurrentSconfig() to ThermalDetails.currentTemperature()
        }
    val current = sconfig?.let { ThermalProfiles.findBySconfig(region, it) }
    HeroCard(
        stringResource(R.string.thermal_temperature_title),
        temperature?.let(details::temperature) ?: "—",
        title =
            when {
                current != null -> stringResource(current.titleRes)
                sconfig != null ->
                    stringResource(R.string.thermal_current_profile_unknown, sconfig)
                else -> stringResource(R.string.thermal_current_profile_unavailable)
            },
        detail = current?.let { details.headline(it.policy) },
        rollValue = true,
    )
}
