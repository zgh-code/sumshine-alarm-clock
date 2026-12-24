/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

/** The notification that says it is time for bed. */
object Reminder {
    private const val NOTE_ID = 3

    /** Shows the reminder, if it and the bedtime alarm are both on. */
    fun show(context: Context) {
        val store = Store.get(context)
        val alarm = store.bedtime
        if (!store.bedReminder || !alarm.on) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("bedtime", "Bedtime reminder", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 101, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val note = NotificationCompat.Builder(context, "bedtime")
            .setSmallIcon(R.drawable.ic_sumshine_note)
            .setContentTitle("Time for bed")
            .setContentText(bedtimeNote(alarm.minute))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(3 * 60 * 60_000L)
            .build()
        manager.notify(NOTE_ID, note)
    }
}
