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
import org.junit.Assert.assertTrue
import org.junit.Test

class BedtimeTest {
    private val zone = ZoneId.of("Europe/London")
    private val weekdays = 0b0011111
    private val night = Sleep(22 * 60 + 45, 6 * 60 + 45)

    private fun at(text: String) = ZonedDateTime.of(LocalDateTime.parse(text), zone)

    private fun bedtime(now: ZonedDateTime, days: Int = weekdays) =
        Alarm(BEDTIME_ID, night.wake, days).let { it.copy(ringAt = it.plan(now).toMillis()) }

    @Test
    fun lengthGoesOverMidnight() {
        assertEquals(480, night.length)
        assertEquals("8 h", lengthText(night.length))
        assertEquals("7 h 35 m", lengthText(455))
        assertEquals(60, Sleep(30, 90).length)
    }

    @Test
    fun eachEndMovesAlone() {
        assertEquals(Sleep(22 * 60, 405), night.moveBed(-45))
        assertEquals(Sleep(15, 405), night.moveBed(90))
        assertEquals(Sleep(1365, 435), night.moveWake(30))
        assertEquals(Sleep(5, 485), night.moveBoth(80))
    }

    @Test
    fun theEndsNeverCross() {
        for (by in -3000..3000 step 5) {
            assertTrue(night.moveBed(by).length in 60..1080)
            assertTrue(night.moveWake(by).length in 60..1080)
            assertEquals(480, night.moveBoth(by).length)
            assertEquals(night.wake, night.moveBed(by).wake)
            assertEquals(night.bed, night.moveWake(by).bed)
            assertTrue(night.moveBoth(by).bed in 0 until DAY_MINUTES)
        }
    }

    @Test
    fun dragsLandOnFiveMinuteSteps() {
        assertEquals(0, stepFrom(1365, 2f))
        assertEquals(5, stepFrom(1365, 3f))
        assertEquals(-5, stepFrom(1365, -4f))
        // A time set on the wheel to an odd minute joins the steps as soon as it is dragged.
        assertEquals(3, stepFrom(402, 1f))
    }

    @Test
    fun reminderComesTheRightLengthBeforeTheAlarm() {
        val now = at("2026-12-23T12:00") // Wednesday
        val alarm = bedtime(now)
        assertEquals(at("2026-12-23T22:45").toMillis(), nextReminder(alarm, night, now))
        // Already in bed on Thursday night, with Friday's alarm waiting: the next one is Sunday night.
        val late = at("2026-12-24T23:30")
        assertEquals(at("2026-12-27T22:45").toMillis(), nextReminder(bedtime(late), night, late))
    }

    @Test
    fun noReminderWithoutAnAlarm() {
        val now = at("2026-12-23T23:30")
        assertEquals(null, nextReminder(bedtime(now).copy(on = false), night, now))
        assertEquals(null, nextReminder(bedtime(now, days = 0), night, now))
    }

    @Test
    fun skippingANightSkipsItsReminder() {
        val now = at("2026-12-23T12:00")
        val alarm = bedtime(now)
        val skipped = alarm.copy(skip = alarm.ringAt).let { it.copy(ringAt = it.plan(now).toMillis()) }
        assertEquals(at("2026-12-24T22:45").toMillis(), nextReminder(skipped, night, now))
    }

    @Test
    fun theOriginalAlarmBecomesBedtime() {
        val first = Alarm(1, 405, on = false)
        val test = Alarm(4, 900, ringAt = 50)
        assertEquals(first, bedtimeFrom(listOf(test, first), 10))
        assertEquals(test, bedtimeFrom(listOf(Alarm(3, on = false), test), 10))
        assertEquals(3, bedtimeFrom(listOf(Alarm(3, on = false)), 10)?.id)
        assertEquals(null, bedtimeFrom(emptyList(), 10))
    }

    @Test
    fun everyDayButtonPicksAllThenClears() {
        for (days in 0..EVERY_DAY) {
            val flip = if (days == EVERY_DAY) EVERY_DAY else days xor EVERY_DAY
            assertEquals(if (days == EVERY_DAY) 0 else EVERY_DAY, days xor flip)
        }
        assertEquals("Every day", daysText(EVERY_DAY))
    }

    @Test
    fun tenToSevenIsNineHours() {
        assertEquals("9 h", lengthText(Sleep(22 * 60, 7 * 60).length))
    }

    @Test
    fun notificationWording() {
        assertEquals("Get ready for bed! Wake up alarm 7:10am", bedtimeNote(7 * 60 + 10))
        assertEquals("Get ready for bed! Wake up alarm 12:05pm", bedtimeNote(12 * 60 + 5))
    }
}
