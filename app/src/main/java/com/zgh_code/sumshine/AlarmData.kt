/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/** A saved alarm. An [id] of 0 means it has not been saved yet. */
data class Alarm(
    val id: Int = 0,
    val minute: Int = 7 * 60,
    val days: Int = 0,
    val mode: OffMode = OffMode.NORMAL,
    val name: String = "",
    val on: Boolean = true,
    val snooze: Boolean = true,
    /** The sound to play, or empty for the built-in chime. */
    val soundUri: String = "",
    val soundName: String = "Chime",
    /** The next ring in epoch milliseconds, or 0 if the alarm is off. */
    val ringAt: Long = 0L,
    /** A single ring to leave out in epoch milliseconds, or 0. */
    val skip: Long = 0L,
)

/** Returns the next time this alarm should ring, after any ring that is being skipped. */
fun Alarm.plan(now: ZonedDateTime): ZonedDateTime {
    val from = if (skipping(now)) Instant.ofEpochMilli(skip).atZone(now.zone) else now
    return nextRing(from, minute, days)
}

/** Returns whether the next ring is being left out. */
fun Alarm.skipping(now: ZonedDateTime): Boolean = skip > now.toInstant().toEpochMilli()

/** Returns whether two alarms are set up the same, whatever their switch says. */
fun sameSettings(a: Alarm, b: Alarm): Boolean =
    a.copy(on = true, ringAt = 0L, skip = 0L) == b.copy(on = true, ringAt = 0L, skip = 0L)

/** Returns the alarm that rings soonest, or null if none are on. */
fun soonest(alarms: List<Alarm>, now: Long): Alarm? =
    alarms.filter { it.on && it.ringAt > now }.minByOrNull { it.ringAt }

/** What rings next, and the [line] of text that goes with it. */
data class NextUp(val at: Long, val line: String)

/** Returns whatever rings first out of the alarms, the snooze and the nap, or null if nothing will. */
fun nextUp(alarms: List<Alarm>, snoozeAt: Long, napAt: Long, now: Long): NextUp? {
    val alarm = soonest(alarms, now)?.let {
        val day = it.ringAt.toTime().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        NextUp(it.ringAt, if (it.name.isBlank()) day else "$day, ${it.name}")
    }
    return listOfNotNull(alarm, NextUp(snoozeAt, "Snoozed"), NextUp(napAt, "Nap"))
        .filter { it.at > now }
        .minByOrNull { it.at }
}

/** Returns the text of the notification before an alarm, such as "Wake up, 7:10am". */
fun soonNote(alarm: Alarm): String {
    val time = clockText(alarm.minute) + halfText(alarm.minute).lowercase()
    return if (alarm.name.isBlank()) time else "${alarm.name}, $time"
}

/** Returns every alarm but the bedtime one, by time of day. */
fun others(alarms: List<Alarm>): List<Alarm> =
    alarms.filter { !it.isBedtime }.sortedWith(compareBy({ it.minute }, { it.id }))

/** Formats a ring as "Rings in 7 h 41 m", or as its day if it is over 24 hours away. */
fun ringsText(now: ZonedDateTime, at: ZonedDateTime): String {
    val span = Duration.between(now, at)
    val day = at.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    return when {
        span <= Duration.ofHours(24) -> "Rings in ${spanText(span)}"
        Duration.between(now.toLocalDate().atStartOfDay(), at.toLocalDate().atStartOfDay()).toDays() >= 7 ->
            "Rings next $day"
        else -> "Rings on $day"
    }
}

private fun pack(text: String) = text.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A").replace("\r", "")
private fun unpack(text: String) = text.replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")

/** Writes alarms as text, one to a line, with the parts split by bars. */
fun encodeAlarms(alarms: List<Alarm>): String = alarms.joinToString("\n") {
    listOf(
        it.id, it.minute, it.days, it.mode.name, pack(it.name), it.on, it.snooze,
        pack(it.soundUri), pack(it.soundName), it.ringAt, it.skip,
    ).joinToString("|")
}

/** Reads text from [encodeAlarms], leaving out any line that makes no sense. */
fun decodeAlarms(text: String): List<Alarm> = text.split("\n").mapNotNull { line ->
    val part = line.split("|")
    if (part.size < 11) return@mapNotNull null
    Alarm(
        id = part[0].toIntOrNull() ?: return@mapNotNull null,
        minute = part[1].toIntOrNull()?.takeIf { it in 0 until DAY_MINUTES } ?: return@mapNotNull null,
        days = (part[2].toIntOrNull() ?: 0) and 0b1111111,
        mode = OffMode.entries.firstOrNull { it.name == part[3] } ?: OffMode.NORMAL,
        name = unpack(part[4]),
        on = part[5] == "true",
        snooze = part[6] == "true",
        soundUri = unpack(part[7]),
        soundName = unpack(part[8]),
        ringAt = part[9].toLongOrNull() ?: 0L,
        skip = part[10].toLongOrNull() ?: 0L,
    )
}
