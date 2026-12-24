/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/** Every change to an alarm, along with its schedule in [AlarmManager]. */
object Alarms {
    const val WAKE = 1
    const val NAP = 2
    const val SNOOZE = 3
    const val TEST = 4
    const val REMIND = 5
    const val KIND = "kind"
    const val ID = "id"

    /** How late an alarm can be after a restart and still ring. */
    private const val LATE_LIMIT = 60 * 60_000L

    /** Saves a new or changed alarm and turns it on. */
    fun save(context: Context, alarm: Alarm): Alarm {
        val store = Store.get(context)
        val old = store.alarm(alarm.id)
        // A skipped day still counts if only the name or sound changed.
        val skip = if (old != null && old.minute == alarm.minute && old.days == alarm.days) old.skip else 0L
        val saved = arm(context, alarm.copy(id = if (alarm.id == 0) store.newId() else alarm.id, skip = skip))
        return keep(context, saved)
    }

    /** Changes an alarm without touching its switch. */
    fun change(context: Context, alarm: Alarm): Alarm {
        val old = Store.get(context).alarm(alarm.id)
        val skip = if (old != null && old.minute == alarm.minute && old.days == alarm.days) old.skip else 0L
        val changed = alarm.copy(on = old?.on ?: alarm.on, skip = skip)
        return keep(context, if (changed.on) arm(context, changed) else changed)
    }

    private fun keep(context: Context, alarm: Alarm): Alarm {
        Store.get(context).put(alarm)
        if (alarm.isBedtime) syncReminder(context)
        return alarm
    }

    /** Sets or clears the bedtime reminder to match the bedtime alarm. */
    fun syncReminder(context: Context) {
        val store = Store.get(context)
        val manager = context.getSystemService(AlarmManager::class.java)
        val note = ringIntent(context, REMIND, 0)
        val at = if (store.bedReminder) nextReminder(store.bedtime, store.sleep, ZonedDateTime.now()) else null
        if (at != null && manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, note)
        } else {
            manager.cancel(note)
        }
    }

    /** Turns an alarm on or off, and forgets any skipped ring. */
    fun turn(context: Context, id: Int, on: Boolean): Alarm? {
        val store = Store.get(context)
        val alarm = store.alarm(id)?.copy(skip = 0L) ?: return null
        return keep(context, if (on) arm(context, alarm) else disarm(context, alarm))
    }

    /** Deletes an alarm and returns it, so it can be put back. */
    fun delete(context: Context, id: Int): Alarm? {
        val store = Store.get(context)
        val alarm = store.alarm(id) ?: return null
        disarm(context, alarm)
        store.alarms = store.alarms.filter { it.id != id }
        return alarm
    }

    /** Restores an alarm returned by [delete]. */
    fun putBack(context: Context, alarm: Alarm) {
        Store.get(context).put(if (alarm.on) arm(context, alarm) else alarm)
    }

    /** Leaves out the next ring of a repeating alarm, or stops leaving it out. */
    fun skipNext(context: Context, id: Int, skip: Boolean): Alarm? {
        val store = Store.get(context)
        val alarm = store.alarm(id) ?: return null
        return keep(context, arm(context, alarm.copy(skip = if (skip) alarm.ringAt else 0L)))
    }

    /** Turns off a one-off alarm once it rings, or moves a repeating one to its next day. */
    fun rang(context: Context, id: Int) {
        val store = Store.get(context)
        val alarm = store.alarm(id) ?: return
        keep(context, if (alarm.days == 0) alarm.copy(on = false, ringAt = 0L) else arm(context, alarm))
    }

    /** Starts a nap, and returns whether Android accepted it. */
    fun setNap(context: Context, minutes: Int): Boolean {
        val at = System.currentTimeMillis() + minutes * 60_000L
        val ok = put(context, NAP, 0, at)
        Store.get(context).napAt = if (ok) at else 0L
        return ok
    }

    /** Cancels the nap. */
    fun clearNap(context: Context) {
        Store.get(context).napAt = 0L
        drop(context, NAP, 0)
    }

    /** Rings [alarm] again after a number of minutes. */
    fun setSnooze(context: Context, minutes: Int, alarm: Alarm) {
        val store = Store.get(context)
        val at = System.currentTimeMillis() + minutes * 60_000L
        store.snoozed = alarm
        store.snoozeAt = if (put(context, SNOOZE, 0, at)) at else 0L
    }

    /** Cancels the snooze. */
    fun clearSnooze(context: Context) {
        Store.get(context).snoozeAt = 0L
        Store.get(context).autoSnoozes = 0
        drop(context, SNOOZE, 0)
    }

    /** Rings once after a number of seconds, to check that alarms work on this phone. */
    fun ringTest(context: Context, seconds: Int): Boolean =
        put(context, TEST, 0, System.currentTimeMillis() + seconds * 1000L)

    /** Schedules everything again, since Android forgets alarms after a restart or a force stop. */
    fun restore(context: Context, restarted: Boolean) {
        val store = Store.get(context)
        val now = System.currentTimeMillis()
        val soon = now + 3000L
        fun justMissed(at: Long) = restarted && at in (now - LATE_LIMIT)..now

        context.getSystemService(AlarmManager::class.java).cancel(ringIntent(context, WAKE, 0, VERSION_1_CODE))
        if (store.retiredId != 0) {
            drop(context, WAKE, store.retiredId)
            store.retiredId = 0
        }
        store.alarms = store.alarms.map { alarm ->
            val late = now - alarm.ringAt
            when {
                !alarm.on -> alarm
                justMissed(alarm.ringAt) -> if (put(context, WAKE, alarm.id, soon)) alarm.copy(ringAt = soon) else alarm
                // About to ring, perhaps because it was missed. Planning it again would skip to the next day.
                alarm.ringAt in now..soon -> alarm.also { put(context, WAKE, it.id, it.ringAt) }
                // Due this very moment, so leave it alone to ring.
                late in 0L..60_000L -> alarm
                // A one-off that is long gone.
                alarm.ringAt != 0L && late > 0 && alarm.days == 0 -> disarm(context, alarm)
                else -> arm(context, alarm)
            }
        }
        if (store.napAt != 0L) store.napAt = again(context, NAP, store.napAt, now, justMissed(store.napAt), soon)
        if (store.snoozeAt != 0L) {
            store.snoozeAt = again(context, SNOOZE, store.snoozeAt, now, justMissed(store.snoozeAt), soon)
        }
        syncReminder(context)
    }

    private fun again(context: Context, kind: Int, at: Long, now: Long, missed: Boolean, soon: Long): Long {
        val time = if (at > now) at else if (missed) soon else return 0L
        return if (put(context, kind, 0, time)) time else 0L
    }

    private fun arm(context: Context, alarm: Alarm): Alarm {
        val at = alarm.plan(ZonedDateTime.now()).toMillis()
        val ok = put(context, WAKE, alarm.id, at)
        return alarm.copy(on = ok, ringAt = if (ok) at else 0L)
    }

    private fun disarm(context: Context, alarm: Alarm): Alarm {
        drop(context, WAKE, alarm.id)
        return alarm.copy(on = false, ringAt = 0L)
    }

    private fun put(context: Context, kind: Int, id: Int, at: Long): Boolean {
        val manager = context.getSystemService(AlarmManager::class.java)
        if (!manager.canScheduleExactAlarms()) return false
        val open = PendingIntent.getActivity(
            context, 100, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, open), ringIntent(context, kind, id))
        return true
    }

    private fun drop(context: Context, kind: Int, id: Int) {
        context.getSystemService(AlarmManager::class.java).cancel(ringIntent(context, kind, id))
    }

    private const val VERSION_1_CODE = 1

    /** Builds the intent for a ring. Alarms with the same [code] would replace each other. */
    private fun ringIntent(
        context: Context, kind: Int, id: Int, code: Int = if (kind == WAKE) 1000 + id else kind,
    ): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, AlarmReceiver::class.java).putExtra(KIND, kind).putExtra(ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
