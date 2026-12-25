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

/** The notifications before an alarm rings and after it is turned off. */
object Notices {
    private const val SOON_TAG = "soon"
    private const val ASK_ID = 4

    /** Shows that an alarm is coming up. It makes no sound, because most people are still asleep. */
    fun soon(context: Context, id: Int) {
        val alarm = Store.get(context).alarm(id) ?: return
        val left = alarm.ringAt - System.currentTimeMillis()
        if (!alarm.on || left <= 0L) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("soon", "Upcoming alarms", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            context, 101, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val note = NotificationCompat.Builder(context, "soon")
            .setSmallIcon(R.drawable.ic_sumshine_note)
            .setContentTitle("Upcoming alarm")
            .setContentText(soonNote(alarm))
            .setContentIntent(open)
            .addAction(
                0, if (alarm.days == 0) "Turn off" else "Skip this one",
                Alarms.ringIntent(context, Alarms.SKIP, id),
            )
            .setTimeoutAfter(left)
            .build()
        manager.notify(SOON_TAG, id, note)
    }

    /** Hides the notification for an alarm that has rung, changed or been turned off. */
    fun clearSoon(context: Context, id: Int) =
        context.getSystemService(NotificationManager::class.java).cancel(SOON_TAG, id)

    /** Asks if you are still awake. The alarm rings again unless this is answered. */
    fun ask(context: Context) {
        val store = Store.get(context)
        if (store.askAt == 0L) return
        store.asked = true
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("awake", "Still awake check", NotificationManager.IMPORTANCE_HIGH)
        )
        val up = Alarms.ringIntent(context, Alarms.UP, 0)
        val note = NotificationCompat.Builder(context, "awake")
            .setSmallIcon(R.drawable.ic_sumshine_note)
            .setContentTitle("Still awake?")
            .setContentText("Tap here, or the alarm rings again at ${timeText((store.askAt + Alarms.ANSWER_TIME).toTime())}.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(up)
            .addAction(0, "I'm up", up)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        manager.notify(ASK_ID, note)
    }

    /** Hides the question. */
    fun clearAsk(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(ASK_ID)
}
