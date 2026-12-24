/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

const val DAY_MINUTES = 1440
const val EVERY_DAY = 0b1111111

/** Returns the bit for a repeat day, from 1 for Monday to 64 for Sunday. No bits means once. */
fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

/** Returns the next ring for a time and its repeat days, always later than [now]. */
fun nextRing(now: ZonedDateTime, minuteOfDay: Int, days: Int): ZonedDateTime {
    for (ahead in 0L..7L) {
        val date = now.toLocalDate().plusDays(ahead)
        if (days != 0 && days and dayBit(date.dayOfWeek) == 0) continue
        val ring = date.atTime(minuteOfDay / 60, minuteOfDay % 60).atZone(now.zone)
        if (ring.isAfter(now)) return ring
    }
    // Only reached if a clock change swallows the time.
    return now.toLocalDate().plusDays(1).atTime(minuteOfDay / 60, minuteOfDay % 60).atZone(now.zone)
}

/** Formats a time as "6:45". */
fun clockText(minuteOfDay: Int): String {
    val hour = (minuteOfDay / 60) % 12
    return "${if (hour == 0) 12 else hour}:${(minuteOfDay % 60).toString().padStart(2, '0')}"
}

/** Returns "AM" or "PM". */
fun halfText(minuteOfDay: Int): String = if (minuteOfDay < DAY_MINUTES / 2) "AM" else "PM"

/** Formats a time as "6:45 AM". */
fun timeText(at: ZonedDateTime): String {
    val minute = at.hour * 60 + at.minute
    return "${clockText(minute)} ${halfText(minute)}"
}

/** Formats a length of time as "7 h 41 m", "18 m" or "42 s". */
fun spanText(span: Duration): String {
    val seconds = span.seconds.coerceAtLeast(0)
    if (seconds < 60) return "$seconds s"
    val minutes = (seconds + 59) / 60
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> "$m m"
        m == 0L -> "$h h"
        else -> "$h h $m m"
    }
}

/** Formats repeat days as "Mon to Fri", "Every day", "Mon, Wed" or "Once". */
fun daysText(days: Int): String = when (days) {
    0 -> "Once"
    EVERY_DAY -> "Every day"
    0b0011111 -> "Mon to Fri"
    0b1100000 -> "Weekends"
    else -> DayOfWeek.entries.filter { days and dayBit(it) != 0 }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) }
}

/** Returns the shortest way round a dial of [count] steps, negative if that is backwards. */
fun shortestWay(from: Int, to: Int, count: Int): Int {
    val ahead = Math.floorMod(to - from, count)
    return if (ahead > count / 2) ahead - count else ahead
}

/** Converts epoch milliseconds to local time. */
fun Long.toTime(): ZonedDateTime = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

/** Converts to epoch milliseconds. */
fun ZonedDateTime.toMillis(): Long = toInstant().toEpochMilli()
