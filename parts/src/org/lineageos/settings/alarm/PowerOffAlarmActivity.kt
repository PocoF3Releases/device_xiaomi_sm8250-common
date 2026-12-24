/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.alarm

import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import org.lineageos.settings.R
import org.lineageos.settings.compose.*

class PowerOffAlarmActivity : PartsActivity() {
    @Composable
    override fun Content() {
        var enabled by remember { mutableStateOf(PowerOffAlarm.isEnabled(this)) }
        PartsPage(stringResource(R.string.power_off_alarm_title), { finish() }) {
            ToggleCard(
                stringResource(R.string.power_off_alarm_title),
                stringResource(R.string.power_off_alarm_summary),
                enabled,
                main = true,
            ) {
                PowerOffAlarm.setEnabled(this@PowerOffAlarmActivity, it)
                enabled = it
            }
        }
    }
}
