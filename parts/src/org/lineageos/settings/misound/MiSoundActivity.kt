/*
 * Copyright (C) 2018 The LineageOS Project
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

package org.lineageos.settings.misound

import android.media.*
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.compose.*
import org.lineageos.settings.compose.HeroCard
import org.lineageos.settings.compose.PartsSwitch

class MiSoundActivity : PartsActivity() {
    @Composable
    override fun Content() {
        val utils = remember { MiSoundUtils.getInstance(applicationContext) }
        val state by utils.state.collectAsStateWithLifecycle()
        var headphones by remember { mutableStateOf(false) }
        val lifecycle = LocalLifecycleOwner.current
        LaunchedEffect(lifecycle) {
            val audio = getSystemService(AudioManager::class.java)
            val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
            fun route(devices: List<AudioDeviceAttributes>) {
                headphones = devices.any {
                    it.type in setOf(
                        AudioDeviceInfo.TYPE_WIRED_HEADSET,
                        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                        AudioDeviceInfo.TYPE_USB_HEADSET,
                        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                        AudioDeviceInfo.TYPE_BLE_HEADSET,
                    )
                }
            }
            val listener = AudioManager.OnDevicesForAttributesChangedListener { _, devices ->
                route(devices)
            }
            lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                utils.requestRefresh()
                try {
                    withContext(Dispatchers.IO) {
                        audio.addOnDevicesForAttributesChangedListener(media, mainExecutor, listener)
                    }
                    route(withContext(Dispatchers.IO) { audio.getDevicesForAttributes(media) })
                    awaitCancellation()
                } catch (error: RuntimeException) {
                    headphones = false
                    Log.w("MiSoundActivity", "Cannot query media route", error)
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) {
                        try {
                            audio.removeOnDevicesForAttributesChangedListener(listener)
                        } catch (error: RuntimeException) {
                            Log.w("MiSoundActivity", "Cannot unregister route", error)
                        }
                    }
                }
            }
        }
        val available = state.available
        val requested = state.enabled
        val eq = state.equalizer
        var customEditRevision by remember { mutableIntStateOf(0) }
        fun apply(onFailure: () -> Unit = {}, action: (MiSoundUtils) -> Unit) {
            val app = applicationContext
            utils.submit(action) {
                onFailure()
                Toast.makeText(app, R.string.misound_apply_failed, Toast.LENGTH_SHORT).show()
            }
        }
        val hifiSupported = utils.isHifiSupported()
        val customSelected = state.preset == MiSoundUtils.CUSTOM
        val rows = mutableListOf<@Composable () -> Unit>()
        PartsPage(stringResource(R.string.misound_title), { finish() }) {
            val presetChoices =
                ResourceChoices(R.array.misound_preset_pref_entries, R.array.misound_preset_pref_values) +
                    (MiSoundUtils.CUSTOM to stringResource(R.string.misound_preset_custom))
            val scenes =
                ResourceChoices(R.array.scenario_selector_titles, R.array.scenario_selector_values)
            val preset = presetChoices.firstOrNull { it.first == state.preset }?.second
            HeroCard(
                stringResource(R.string.misound_title),
                scenes.firstOrNull { it.first == state.scenario.toString() }?.second.orEmpty(),
                Modifier.toggleable(
                    requested,
                    enabled = available || requested,
                    role = Role.Switch,
                ) { enabled ->
                    apply { check(it.setEnabled(enabled)) }
                },
                title =
                    stringResource(
                        when {
                            !available -> R.string.misound_unavailable
                            state.paused -> R.string.misound_paused_for_calls
                            else -> R.string.misound_summary
                        }
                    ),
                detail =
                    preset
                        ?.takeIf { eq }
                        ?.let { stringResource(R.string.misound_eq_enabled_title) + " • " + it },
                active = requested,
                trailing = { PartsSwitch(requested, available || requested) },
            )
            if (headphones) {
                val catalog =
                    ResourceChoices(
                        R.array.misound_headset_pref_entries,
                        R.array.misound_headset_pref_values,
                    )
                val choices = remember(catalog, state.supportedHeadsets, state.headset) {
                    val supported = state.supportedHeadsets.toSet()
                    val supportedChoices = catalog.filter { it.first.toIntOrNull() in supported }
                    if (supportedChoices.isEmpty()) catalog else {
                        // Keep the label for a saved legacy profile until a new one is selected.
                        catalog.filter { it in supportedChoices || it.first == state.headset.toString() }
                    }
                }
                rows += {
                    ChoiceCard(
                        stringResource(R.string.misound_headset_title),
                        state.headset.toString(),
                        choices,
                        available && requested,
                        choiceIcon = { id, selected ->
                            ChoiceIcon(
                                when (id.toIntOrNull()) {
                                    15,
                                    16,
                                    17 -> DialogSymbols.headphones
                                    26,
                                    27 -> DialogSymbols.bluetooth
                                    else -> DialogSymbols.earbuds
                                },
                                selected,
                            )
                        },
                    ) { value ->
                        apply { it.setHeadsetType(value.toInt()) }
                    }
                }
            }
            rows += {
                ToggleCard(
                    stringResource(R.string.misound_eq_enabled_title),
                    stringResource(R.string.misound_eq_enabled_summary),
                    eq,
                    available && requested,
                ) { enabled ->
                    apply { it.setEqualizerEnabled(enabled) }
                }
            }
            val presetSymbols =
                listOf(
                    MiSoundIcons.sliders_vertical,
                    MiSoundIcons.electric_guitar,
                    MiSoundIcons.saxophone,
                    MiSoundIcons.disc_3,
                    MiSoundIcons.piano,
                    MiSoundIcons.mic_vocal,
                    MiSoundIcons.harmonica,
                    MiSoundIcons.audio_lines,
                    MiSoundIcons.guitar,
                    MiSoundIcons.disco_ball,
                    MiSoundIcons.hand_metal,
                    MiSoundIcons.bass_booster,
                    MiSoundIcons.scale,
                    MiSoundIcons.mic,
                    MiSoundIcons.bass_reduction,
                    MiSoundIcons.treble_reduction,
                    MiSoundIcons.soft_bass,
                    MiSoundIcons.soft_treble,
                    MiSoundIcons.sliders_vertical,
                )
            val presetIcons =
                presetChoices
                    .mapIndexed { index, choice -> choice.first to presetSymbols[index] }
                    .toMap()
            rows += {
                ChoiceCard(
                    stringResource(R.string.misound_preset_title),
                    state.preset,
                    presetChoices,
                    available && requested && eq,
                    choiceIcon = { id, selected ->
                        ChoiceIcon(presetIcons[id] ?: MiSoundIcons.sliders_vertical, selected)
                    },
                ) { value ->
                    apply { it.setLevel(value) }
                }
            }
            if (customSelected)
                rows += {
                    CustomEqualizerCard(
                        state.customLevels,
                        available && requested && eq,
                        customEditRevision,
                    ) {
                        band,
                        level ->
                        apply(onFailure = { customEditRevision++ }) { it.setCustomLevel(band, level) }
                    }
                }
            rows += {
                ChoiceCard(
                    stringResource(R.string.music_headset_scenario_select),
                    state.scenario.toString(),
                    scenes,
                    available && requested,
                    choiceIcon = { id, selected ->
                        ChoiceIcon(
                            when (id) {
                                "1" -> DialogSymbols.music_note
                                "2" -> DialogSymbols.movie
                                "3" -> DialogSymbols.mic
                                else -> DialogSymbols.auto_awesome
                            },
                            selected,
                        )
                    },
                ) { value ->
                    apply { it.setScenario(value.toInt()) }
                }
            }
            if (state.surroundSupported)
                rows += {
                    ToggleCard(
                        stringResource(R.string.misound_surround_title),
                        stringResource(if (state.surroundAvailable) R.string.misound_surround_summary
                            else R.string.misound_supported_headphones_required),
                        state.surroundRequested,
                        available && requested && (state.surroundAvailable || state.surroundRequested),
                    ) { enabled ->
                        apply { it.setSurroundEnabled(enabled) }
                    }
                }
            if (state.earCompensationSupported) {
                rows += {
                    ToggleCard(
                        stringResource(R.string.misound_ear_compensation_title),
                        stringResource(if (state.earCompensationAvailable)
                            R.string.misound_ear_compensation_summary
                            else R.string.misound_supported_headphones_required),
                        state.earCompensationRequested,
                        available && requested &&
                            (state.earCompensationAvailable || state.earCompensationRequested),
                    ) { enabled ->
                        apply { it.setEarCompensationEnabled(enabled) }
                    }
                }
                rows += {
                    ChoiceCard(
                        stringResource(R.string.misound_ear_compensation_preset_title),
                        state.earCompensationPreset.toString(),
                        ResourceChoices(R.array.misound_ear_compensation_pref_entries,
                            R.array.misound_ear_compensation_pref_values),
                        available && requested && state.earCompensationRequested &&
                            state.earCompensationAvailable,
                        choiceIcon = { _, selected ->
                            ChoiceIcon(DialogSymbols.headphones, selected)
                        },
                    ) { value ->
                        apply { it.setEarCompensationPreset(value.toInt()) }
                    }
                }
            }
            if (hifiSupported)
                rows += {
                    ToggleCard(
                        stringResource(R.string.misound_hifi_title),
                        stringResource(R.string.misound_hifi_summary),
                        state.hifi,
                        available && requested,
                    ) { enabled ->
                        apply { it.setHifiMode(if (enabled) 1 else 0) }
                    }
                }
            rows += {
                ToggleCard(
                    stringResource(R.string.misound_pause_calls_title),
                    stringResource(R.string.misound_pause_calls_summary),
                    state.pauseDuringCalls,
                    available,
                ) { enabled ->
                    apply { it.setPauseDuringCallsEnabled(enabled) }
                }
            }
            rows.forEachIndexed { index, row -> PreferenceRow(index, rows.size, row) }
        }
    }
}

/** Stock-equivalent custom curve: seven bands, -10..10 dB in 0.5 dB steps. */
@Composable
private fun CustomEqualizerCard(
    levels: List<Float>,
    enabled: Boolean,
    resetRevision: Int,
    change: (Int, Float) -> Unit,
) {
    val haptics = rememberPartsHaptics()
    Card(
        Modifier.fillMaxWidth(),
        shape = LocalPreferenceShape.current,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                stringResource(R.string.misound_custom_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.misound_custom_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            levels.forEachIndexed { band, saved ->
                var draft by remember(band, saved, resetRevision) { mutableFloatStateOf(saved) }
                val label = stringResource(R.string.misound_custom_band, band + 1)
                val value = stringResource(R.string.misound_custom_gain, draft)
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text(
                        value,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Slider(
                    value = draft,
                    onValueChange = {
                        val level = Math.round(it * 2f) / 2f
                        if (level != draft) haptics.detent()
                        draft = level
                    },
                    onValueChangeFinished = { change(band, draft) },
                    valueRange = MiSoundUtils.LEVEL_RANGE,
                    steps = 39,
                    enabled = enabled,
                    modifier =
                        Modifier.semantics {
                            contentDescription = label
                            stateDescription = value
                        },
                )
            }
        }
    }
}
