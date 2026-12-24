/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.thermal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.compose.*

class ThermalInfoActivity : PartsActivity() {
    @Composable
    override fun Content() {
        var selected by rememberSaveable { mutableIntStateOf(-1) }
        var revision by remember { mutableIntStateOf(0) }
        OnResume { revision++ }
        val region = remember(revision) { ThermalUtils.getSelectedRegion() }
        val profiles = ThermalProfiles.getProfiles(region)
        val profile = profiles.firstOrNull { it.storageState == selected }
        val details =
            remember(resources.configuration) { ThermalDetails(this@ThermalInfoActivity) }
        PageStack(
            profile?.storageState,
            { selected = -1 },
            { state ->
                profiles
                    .firstOrNull { it.storageState == state }
                    ?.let {
                        PartsPage(stringResource(it.titleRes), { selected = -1 }) {
                            ProfileDetails(it, details)
                        }
                    }
            },
        ) {
            PartsPage(stringResource(R.string.thermal_info_title), { finish() }) {
                ThermalStatusCard(region, details)
                Note(stringResource(R.string.thermal_info_intro))
                Note(stringResource(R.string.thermal_temperature_note))
                val choices = ThermalProfiles.getChoices(region)
                ProfileRows(choices, details) { selected = it }
                SectionTitle(stringResource(R.string.thermal_automatic_title))
                ProfileRows(profiles.filter { it !in choices }, details) { selected = it }
            }
        }
    }

    @Composable
    private fun ProfileRows(
        profiles: List<ThermalProfiles.Profile>,
        details: ThermalDetails,
        open: (Int) -> Unit,
    ) =
        profiles.forEachIndexed { index, item ->
            PreferenceRow(index, profiles.size) {
                ProfileRow(item, details) { open(item.storageState) }
            }
        }

    @Composable
    private fun ProfileRow(
        item: ThermalProfiles.Profile,
        details: ThermalDetails,
        open: () -> Unit,
    ) {
        Card(
            onClick = open,
            modifier = Modifier.fillMaxWidth(),
            shape = LocalPreferenceShape.current,
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ThermalProfileIcon(item.iconRes)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(item.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(item.summaryRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        details.headline(item.policy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Icon(
                    PartsIcons.Chevron,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    @Composable
    private fun ProfileDetails(
        profile: ThermalProfiles.Profile,
        details: ThermalDetails,
    ) {
        val limits = remember(profile, details) { details.limits(profile.policy) }
        val effects = remember(profile, details) { details.effects(profile.policy) }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ThermalProfileIcon(profile.iconRes)
            Text(
                stringResource(profile.summaryRes),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        SectionTitle(stringResource(R.string.thermal_limits_title))
        limits.forEachIndexed { index, limit ->
            PreferenceRow(index, limits.size) { LimitCard(limit, details) }
        }
        Note(stringResource(R.string.thermal_limits_note))
        SectionTitle(stringResource(R.string.thermal_effects_title))
        effects.forEachIndexed { index, effect ->
            PreferenceRow(index, effects.size) {
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = LocalPreferenceShape.current,
                    color = MaterialTheme.colorScheme.surfaceBright,
                ) {
                    ValueRow(effect.title, effect.value, Modifier.padding(16.dp))
                }
            }
        }
        Text(
            profile.policy.configName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
        )
    }

    @Composable
    private fun LimitCard(limits: ThermalDetails.Limits, details: ThermalDetails) {
        Surface(
            Modifier.fillMaxWidth(),
            shape = LocalPreferenceShape.current,
            color = MaterialTheme.colorScheme.surfaceBright,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(limits.title, style = MaterialTheme.typography.titleMedium)
                limits.steps.forEachIndexed { index, step ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ValueRow(details.range(limits.steps, index), details.speed(step.limit))
                        Box(
                            Modifier.fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                Modifier.fillMaxWidth((step.limit / limits.full).toFloat())
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ValueRow(label: String, value: String, modifier: Modifier = Modifier) {
        Row(
            modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                value,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    @Composable
    private fun Note(text: String) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp).padding(top = 4.dp, bottom = 12.dp),
        )
    }
}
