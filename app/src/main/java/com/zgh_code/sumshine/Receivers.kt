/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** Receives each alarm from Android at the moment it is due. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getIntExtra(Alarms.KIND, Alarms.WAKE)
        val id = intent.getIntExtra(Alarms.ID, 0)
        when (kind) {
            Alarms.REMIND -> {
                Reminder.show(context)
                return Alarms.syncReminder(context)
            }
            Alarms.SOON -> return Notices.soon(context, id)
            Alarms.SKIP -> return Alarms.skipSoon(context, id)
            Alarms.ASK -> return Notices.ask(context)
            Alarms.UP -> return Alarms.endCheck(context)
        }
        if (kind == Alarms.WAKE && Store.get(context).alarm(id)?.on != true) return
        RingService.holdAwake(context)
        ContextCompat.startForegroundService(context, RingService.intent(context, RingService.RING, kind, id))
    }
}

/** Schedules alarms again after a restart, an app update, or a clock or time zone change. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val restarted = when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED -> true
            Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> false
            else -> return
        }
        Alarms.restore(context, restarted)
    }
}
