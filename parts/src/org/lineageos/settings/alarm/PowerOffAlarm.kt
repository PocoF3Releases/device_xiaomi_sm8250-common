/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import androidx.core.content.edit
import org.lineageos.settings.utils.PartsPreferences

/**
 * Tells Qualcomm's PowerOffAlarm app about the next alarm, so that a phone that is off starts
 * two minutes before it. Off until the user asks for it: nobody expects a phone to turn itself on.
 */
object PowerOffAlarm {
    private const val PACKAGE = "com.qualcomm.qti.poweroffalarm"
    private const val ACTION_SET = "org.codeaurora.poweroffalarm.action.SET_ALARM"
    private const val ACTION_CANCEL = "org.codeaurora.poweroffalarm.action.CANCEL_ALARM"
    private const val ENABLED = "power_off_alarm"
    private const val TIME = "power_off_alarm_time"

    private fun prefs(context: Context) = PartsPreferences.getDefaultSharedPreferences(context)

    fun isEnabled(context: Context) = prefs(context).getBoolean(ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(ENABLED, enabled) }
        update(context)
    }

    fun nextAlarm(context: Context): Long? =
        context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime

    fun update(context: Context) {
        val old = prefs(context).getLong(TIME, 0)
        val next = if (isEnabled(context)) nextAlarm(context) ?: 0 else 0
        if (old != 0L) send(context, ACTION_CANCEL, old)
        if (next != 0L) send(context, ACTION_SET, next)
        prefs(context).edit { putLong(TIME, next) }
    }

    private fun send(context: Context, action: String, time: Long) =
        context.sendBroadcastAsUser(
            Intent(action)
                .setPackage(PACKAGE)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra("time", time),
            UserHandle.SYSTEM,
        )
}

class NextAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED,
            Intent.ACTION_TIME_CHANGED -> PowerOffAlarm.update(context)
        }
    }
}
