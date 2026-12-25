/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmDataTest {
    private val zone = ZoneId.of("Europe/London")
    private val weekdays = 0b0011111

    private fun at(text: String) = ZonedDateTime.of(LocalDateTime.parse(text), zone)

    @Test
    fun savesAndReadsBackExactly() {
        val alarms = listOf(
            Alarm(1, 405, weekdays, OffMode.TYPE, "Lectures", true, true, "", "Chime", 1798094700000, 0),
            Alarm(2, 0, 0, OffMode.NORMAL, "", false, false, "content://media/internal/1?a=1|2%7C", "Odd | name % %7C"),
            Alarm(3, 1439, 0b1100000, OffMode.TAP, "Line\nbreak and ☀", true, true, skip = 5),
        )
        assertEquals(alarms, decodeAlarms(encodeAlarms(alarms)))
        assertEquals(emptyList<Alarm>(), decodeAlarms(encodeAlarms(emptyList())))
    }

    @Test
    fun brokenLinesAreLeftOut() {
        val good = encodeAlarms(listOf(Alarm(id = 7)))
        assertEquals(listOf(Alarm(id = 7)), decodeAlarms("junk\n$good\n1|9999|0|NORMAL||true|true|||0|0\nx|5|0|NORMAL||true|true|||0|0"))
        // A setting from a newer version falls back instead of losing the alarm.
        assertEquals(OffMode.NORMAL, decodeAlarms(good.replace("NORMAL", "SING")).single().mode)
    }

    @Test
    fun skippingLeavesOutExactlyOneRing() {
        val now = at("2026-12-24T23:00") // Thursday
        val alarm = Alarm(1, 405, weekdays)
        val friday = alarm.plan(now)
        assertEquals(at("2026-12-25T06:45"), friday)
        val skipped = alarm.copy(skip = friday.toMillis())
        assertTrue(skipped.skipping(now))
        assertEquals(at("2026-12-28T06:45"), skipped.plan(now))
        // Once the skipped time has passed, it is an ordinary alarm again.
        val later = at("2026-12-28T06:45")
        assertFalse(skipped.skipping(later))
        assertEquals(at("2026-12-29T06:45"), skipped.plan(later))
    }

    @Test
    fun othersAreByTimeOfDayWithoutBedtime() {
        val alarms = listOf(
            Alarm(1, 900, on = true, ringAt = 5000), Alarm(2, 350, on = false),
            Alarm(3, 405, on = true, ringAt = 2000), Alarm(4, 100, on = true, ringAt = 9000),
        )
        assertEquals(3, soonest(alarms, 1000)?.id)
        assertEquals(listOf(4, 2, 3, 1), others(alarms + Alarm(BEDTIME_ID, 200)).map { it.id })
        assertEquals(1, soonest(alarms, 2000)?.id)
        assertEquals(null, soonest(listOf(Alarm(2, on = false)), 0))
    }

    @Test
    fun sameSettingsIgnoresTheSwitch() {
        val a = Alarm(1, 405, on = true, ringAt = 50)
        assertTrue(sameSettings(a, a.copy(on = false, ringAt = 0, skip = 9)))
        assertFalse(sameSettings(a, a.copy(name = "Gym")))
    }

    @Test
    fun theWidgetShowsWhateverRingsFirst() {
        val now = ZonedDateTime.now().toInstant().toEpochMilli()
        val hour = 3_600_000L
        val alarm = Alarm(id = 1, name = "Class", ringAt = now + 3 * hour)
        assertEquals(null, nextUp(emptyList(), 0L, 0L, now))
        assertEquals(null, nextUp(listOf(alarm.copy(on = false)), now - hour, 0L, now))
        assertEquals(alarm.ringAt, nextUp(listOf(alarm), 0L, 0L, now)?.at)
        assertTrue(nextUp(listOf(alarm), 0L, 0L, now)!!.line.endsWith("day, Class"))
        assertEquals("Snoozed", nextUp(listOf(alarm), now + hour, now + 2 * hour, now)?.line)
        assertEquals("Nap", nextUp(listOf(alarm), 0L, now + 2 * hour, now)?.line)
    }

    @Test
    fun theUpcomingNotificationNamesTheAlarm() {
        assertEquals("Wake up, 7:10am", soonNote(Alarm(minute = 430, name = "Wake up")))
        assertEquals("1:05pm", soonNote(Alarm(minute = 785)))
    }
}
