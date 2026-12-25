/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.time.ZonedDateTime

/** Plays the alarm until it is turned off, snoozed or missed. */
class RingService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val store by lazy { Store.get(this) }
    private var player: MediaPlayer? = null
    private var playing = false
    private var focus: AudioFocusRequest? = null
    private var startedAt = 0L

    private val sound: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            RING -> ring(intent.getIntExtra(Alarms.KIND, Alarms.WAKE), intent.getIntExtra(Alarms.ID, 0))
            SNOOZE -> if (Ring.active) snooze() else stopSelf()
            STOP -> if (Ring.active) stopRinging() else stopSelf()
            else -> if (!Ring.active) stopSelf()
        }
        return START_REDELIVER_INTENT
    }

    private fun ring(kind: Int, id: Int) {
        val already = Ring.active
        val alarm = when (kind) {
            Alarms.NAP -> Alarm(id = Ring.NAP_ID, name = "Nap", mode = store.napMode)
            Alarms.SNOOZE -> store.snoozed
            Alarms.CHECK -> store.checked
            Alarms.TEST -> (soonest(store.alarms, System.currentTimeMillis()) ?: Alarm()).copy(snooze = false)
            else -> store.alarm(id) ?: Alarm()
        }
        when (kind) {
            Alarms.WAKE -> Alarms.rang(this, id)
            Alarms.NAP -> store.napAt = 0L
            Alarms.SNOOZE -> store.snoozeAt = 0L
        }
        if (kind == Alarms.WAKE || kind == Alarms.SNOOZE || kind == Alarms.CHECK) Alarms.endCheck(this)
        if (!already) {
            if (kind != Alarms.SNOOZE) store.autoSnoozes = 0
            Ring.begin(store, kind, alarm)
        } else if (kind != Alarms.TEST && (Ring.kind == Alarms.TEST || alarm.mode > Ring.alarm.mode)) {
            // Two at once: the one that is harder to turn off wins, so an easy one can't cancel its math.
            Ring.begin(store, kind, alarm)
            main.removeCallbacks(giveUp)
            main.postDelayed(giveUp, RING_LIMIT)
        }
        ServiceCompat.startForeground(
            this, NOTE_ID, notification(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0,
        )
        if (Ring.appVisible) startActivity(RingActivity.intent(this))
        if (already) return NextAlarmWidget.refresh(this)

        holdAwake(this)
        takeFocus()
        play(alarm.soundUri)
        if (store.vibrate) vibrate()
        main.postDelayed(giveUp, RING_LIMIT)
        NextAlarmWidget.refresh(this)
    }

    private fun play(uri: String) {
        val next = MediaPlayer()
        player = next
        playing = false
        try {
            next.setAudioAttributes(sound)
            next.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            next.isLooping = true
            next.setOnPreparedListener {
                if (player === it) {
                    playing = true
                    startedAt = SystemClock.elapsedRealtime()
                    main.removeCallbacks(louder)
                    louder.run()
                    it.start()
                }
            }
            next.setOnErrorListener { failed, _, _ ->
                if (player === failed) soundFailed(uri)
                true
            }
            if (uri.isEmpty()) {
                resources.openRawResourceFd(R.raw.sumshine_chime).use {
                    next.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            } else {
                next.setDataSource(this, Uri.parse(uri))
                // A sound file that never loads must not mean a silent alarm.
                main.postDelayed({ if (player === next && !playing) soundFailed(uri) }, 4000)
            }
            next.prepareAsync()
        } catch (e: Exception) {
            Log.w("Sumshine", "Could not play $uri", e)
            soundFailed(uri)
        }
    }

    private fun soundFailed(uri: String) {
        releasePlayer()
        if (uri.isEmpty()) vibrate() else play("")
    }

    private val louder = object : Runnable {
        override fun run() {
            val build = store.buildSeconds * 1000f
            val done = if (build <= 0f) 1f else {
                ((SystemClock.elapsedRealtime() - startedAt) / build).coerceIn(0f, 1f)
            }
            val volume = 0.06f + 0.94f * done * done
            try {
                player?.setVolume(volume, volume)
            } catch (e: IllegalStateException) {
                return
            }
            if (done < 1f) main.postDelayed(this, 250)
        }
    }

    private fun releasePlayer() {
        main.removeCallbacks(louder)
        val old = player
        player = null
        playing = false
        old?.release()
    }

    private fun takeFocus() {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(sound)
            .build()
        getSystemService(AudioManager::class.java).requestAudioFocus(request)
        focus = request
    }

    private fun vibrator(): Vibrator = getSystemService(VibratorManager::class.java).defaultVibrator

    private fun vibrate() {
        val pattern = VibrationEffect.createWaveform(longArrayOf(0, 500, 700, 500, 1300), 0)
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator().vibrate(pattern, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator().vibrate(pattern, sound)
        }
    }

    private fun snooze() {
        if (Ring.alarm.snooze) Alarms.setSnooze(this, store.snoozeMinutes, Ring.alarm)
        quiet()
    }

    private fun stopRinging() {
        store.autoSnoozes = 0
        if (Ring.kind != Alarms.TEST) Alarms.done(this, Ring.alarm)
        quiet()
    }

    /** Ends a ring that nobody answered, trying three more times before giving up. */
    private val giveUp = Runnable {
        if (Ring.kind != Alarms.TEST && store.autoSnoozes < 3) {
            store.autoSnoozes += 1
            Alarms.setSnooze(this, store.snoozeMinutes, Ring.alarm)
        } else if (Ring.kind != Alarms.TEST) {
            store.autoSnoozes = 0
            noteMissed()
        }
        quiet()
    }

    private fun quiet() {
        silence()
        Ring.end()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun silence() {
        main.removeCallbacksAndMessages(null)
        releasePlayer()
        vibrator().cancel()
        focus?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focus = null
        letSleep()
    }

    override fun onDestroy() {
        silence()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel("ring", "Alarms", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "Shows the alarm when it rings"
        channel.setSound(null, null)
        channel.enableVibration(false)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        manager.createNotificationChannel(channel)

        val open = PendingIntent.getActivity(
            this, 1, RingActivity.intent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val normal = Ring.alarm.mode == OffMode.NORMAL
        val builder = NotificationCompat.Builder(this, "ring")
            .setSmallIcon(R.drawable.ic_sumshine_note)
            .setContentTitle(if (Ring.isNap) "Nap over" else timeText(ZonedDateTime.now()))
            .setContentText(if (normal) Ring.alarm.name.ifBlank { "Alarm" } else "Open to solve and turn off")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
        if (normal) builder.addAction(0, "Stop", action(STOP, 2))
        if (Ring.alarm.snooze) {
            builder.addAction(0, "Snooze ${store.snoozeMinutes} min", action(SNOOZE, 3))
        }
        return builder.build()
    }

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, intent(this, name), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun noteMissed() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("missed", "Missed alarms", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val note = NotificationCompat.Builder(this, "missed")
            .setSmallIcon(R.drawable.ic_sumshine_note)
            .setContentTitle("Missed alarm")
            .setContentText("It stopped at ${timeText(ZonedDateTime.now())} after ringing four times.")
            .setAutoCancel(true)
            .build()
        manager.notify(MISSED_ID, note)
    }

    companion object {
        const val RING = "com.zgh_code.sumshine.RING"
        const val STOP = "com.zgh_code.sumshine.STOP"
        const val SNOOZE = "com.zgh_code.sumshine.SNOOZE"
        private const val NOTE_ID = 1
        private const val MISSED_ID = 2
        private const val RING_LIMIT = 10 * 60_000L

        private var awake: PowerManager.WakeLock? = null

        fun intent(context: Context, action: String, kind: Int = Alarms.WAKE, id: Int = 0): Intent =
            Intent(context, RingService::class.java).setAction(action)
                .putExtra(Alarms.KIND, kind).putExtra(Alarms.ID, id)

        /** Keeps the phone awake between the alarm firing and the sound starting. */
        fun holdAwake(context: Context) {
            if (awake?.isHeld == true) return
            awake = context.applicationContext.getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sumshine:ring")
                .also { it.acquire(RING_LIMIT + 60_000L) }
        }

        private fun letSleep() {
            awake?.let { if (it.isHeld) it.release() }
            awake = null
        }
    }
}
