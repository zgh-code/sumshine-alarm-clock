/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle

/** A phone setting that could stop an alarm from being seen or heard. */
class Trouble(
    val name: String,
    val why: String,
    val short: String,
    val ok: Boolean,
    private val screen: (Context) -> Intent,
) {
    /** Opens the phone setting. */
    fun fix(context: Context) {
        try {
            context.startActivity(screen(context))
        } catch (e: ActivityNotFoundException) {
            context.startActivity(appDetails(context))
        }
    }
}

private fun appDetails(context: Context) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

/** Checks for phone settings that could stop an alarm. */
object Troubles {
    /** Returns every check, whether or not there is a problem. */
    fun all(context: Context): List<Trouble> {
        val app = Uri.fromParts("package", context.packageName, null)
        return listOf(
            Trouble(
                "Exact alarms", "Needed to ring on time.", "Exact alarms are switched off.",
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
            ) { Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app) },
            Trouble(
                "Notifications", "Needed to show the alarm.", "Notifications are off, so the alarm can't show.",
                NotificationManagerCompat.from(context).areNotificationsEnabled(),
            ) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, it.packageName)
            },
            Trouble(
                "Full screen", "Needed to show over the lock screen.", "The alarm can't fill a locked screen.",
                Build.VERSION.SDK_INT < 34 ||
                    context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
            ) {
                if (Build.VERSION.SDK_INT >= 34) {
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app)
                } else {
                    appDetails(it)
                }
            },
            Trouble(
                "Alarm volume", "This is the phone's own alarm volume.", "Your phone's alarm volume is at zero.",
                context.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM) > 0,
            ) { Intent(Settings.ACTION_SOUND_SETTINGS) },
            battery(context),
        )
    }

    /** Checks battery limits. With no short text, it only shows in Settings. */
    private fun battery(context: Context) = Trouble(
        "Battery", "Tap Fix, then Battery, then Unrestricted, so Samsung doesn't put the app to sleep.", "",
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
    ) { appDetails(it) }

    /** Returns the first problem worth showing on the alarms page, if an alarm is [waiting]. */
    @Composable
    fun first(context: Context, waiting: Boolean): Trouble? {
        val list by watch(context)
        return if (waiting) list.firstOrNull { !it.ok && it.short.isNotEmpty() } else null
    }

    /** Returns [all], checked again each time the app is opened or returned to. */
    @Composable
    fun watch(context: Context): State<List<Trouble>> {
        val activity = LocalActivity.current as? ComponentActivity
        return produceState(remember { all(context) }, activity) {
            activity?.lifecycle?.repeatOnLifecycle(Lifecycle.State.RESUMED) { value = all(context) }
        }
    }
}
