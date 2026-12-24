/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/** The id of the bedtime alarm, which is kept in the same list as the others. */
const val BEDTIME_ID = -1

/** Whether this is the alarm set on the Bedtime page. */
val Alarm.isBedtime: Boolean get() = id == BEDTIME_ID

/** A night, as the minutes of the day it starts and ends. */
data class Sleep(val bed: Int, val wake: Int) {
    val length: Int get() = Math.floorMod(wake - bed, DAY_MINUTES)

    /** Moves bedtime, keeping between 1 and 18 hours of sleep so the two ends never cross. */
    fun moveBed(by: Int): Sleep = copy(bed = Math.floorMod(wake - (length - by).coerceIn(60, 1080), DAY_MINUTES))

    /** Moves the wake time, within the same limits as [moveBed]. */
    fun moveWake(by: Int): Sleep = copy(wake = Math.floorMod(bed + (length + by).coerceIn(60, 1080), DAY_MINUTES))

    /** Moves the whole night without changing its length. */
    fun moveBoth(by: Int) = Sleep(Math.floorMod(bed + by, DAY_MINUTES), Math.floorMod(wake + by, DAY_MINUTES))
}

/** Returns how far to move [from] to reach the 5 minute step nearest a drag of [by] minutes. */
fun stepFrom(from: Int, by: Float): Int = Math.round((from + by) / 5f) * 5 - from

/** Formats a length of sleep as "8 h" or "7 h 35 m". */
fun lengthText(minutes: Int): String = when {
    minutes == 0 -> "0 h"
    else -> spanText(Duration.ofMinutes(minutes.toLong()))
}

/** Returns the text of the bedtime notification. */
fun bedtimeNote(wake: Int): String =
    "Get ready for bed! Wake up alarm ${clockText(wake)}${halfText(wake).lowercase()}"

/**
 * Returns when to show the bedtime reminder, or null if there is nothing to wait for.
 *
 * This is one night's sleep before the next ring. If that moment has gone, it is the same time
 * before the ring after it.
 */
fun nextReminder(alarm: Alarm, sleep: Sleep, now: ZonedDateTime): Long? {
    if (!alarm.on || alarm.ringAt == 0L || sleep.length == 0) return null
    val night = sleep.length * 60_000L
    val first = alarm.ringAt - night
    if (first > now.toMillis()) return first
    if (alarm.days == 0) return null
    val after = nextRing(Instant.ofEpochMilli(alarm.ringAt).atZone(now.zone), alarm.minute, alarm.days)
    return (after.toMillis() - night).takeIf { it > now.toMillis() }
}

/** Returns the alarm from an older version that should become the bedtime alarm. */
fun bedtimeFrom(alarms: List<Alarm>, now: Long): Alarm? =
    alarms.firstOrNull { it.id == 1 } ?: soonest(alarms, now) ?: alarms.firstOrNull()
