/*
 * Copyright (C) 2020 Paranoid Android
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

package org.lineageos.settings.speaker

import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.lineageos.settings.R
import org.lineageos.settings.compose.ChangingIcon
import org.lineageos.settings.compose.HeroCard
import org.lineageos.settings.compose.PartsActivity
import org.lineageos.settings.compose.PartsIcons
import org.lineageos.settings.compose.PartsPage

class ClearSpeakerActivity : PartsActivity() {
    private val tone by lazy { CleaningTone(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    override fun Content() {
        PartsPage(stringResource(R.string.clear_speaker_title), { finish() }) {
            var remaining by remember { mutableIntStateOf(CleaningTone.DURATION_MS) }
            LaunchedEffect(tone.playing) {
                remaining = CleaningTone.DURATION_MS
                val end = SystemClock.elapsedRealtime() + CleaningTone.DURATION_MS
                while (tone.playing) {
                    remaining = (end - SystemClock.elapsedRealtime()).toInt().coerceAtLeast(0)
                    delay(100)
                }
            }
            HeroCard(
                stringResource(R.string.clear_speaker_summary),
                DateUtils.formatElapsedTime((remaining + 999) / 1000L),
                trailing = {
                    FilledIconToggleButton(
                        checked = tone.playing,
                        onCheckedChange = {
                            if (tone.playing) tone.stop()
                            else if (!tone.start())
                                Toast.makeText(
                                        this@ClearSpeakerActivity,
                                        R.string.parts_apply_failed,
                                        Toast.LENGTH_SHORT,
                                    )
                                    .show()
                        },
                        shapes = IconButtonDefaults.toggleableShapes(),
                        modifier =
                            Modifier.size(64.dp).semantics {
                                role = Role.Switch
                                toggleableState = ToggleableState(tone.playing)
                            },
                    ) {
                        ChangingIcon(tone.playing) {
                            Icon(
                                if (it) PartsIcons.Stop else PartsIcons.Play,
                                stringResource(R.string.clear_speaker_title),
                                Modifier.size(32.dp),
                            )
                        }
                    }
                },
            ) {
                val progress by
                    animateFloatAsState(
                        1f - remaining.toFloat() / CleaningTone.DURATION_MS,
                        ProgressIndicatorDefaults.ProgressAnimationSpec,
                        label = "cleaning progress",
                    )
                // The wave shows that the tone is playing, and lies flat otherwise.
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceBright,
                    amplitude = {
                        if (tone.playing) WavyProgressIndicatorDefaults.indicatorAmplitude(it)
                        else 0f
                    },
                )
            }
            Text(
                stringResource(R.string.clear_speaker_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }

    override fun onStop() {
        tone.stop()
        super.onStop()
    }
}
