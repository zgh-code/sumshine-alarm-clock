/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimesTest {
    private val zone = ZoneId.of("Europe/London")
    private val weekdays = 0b0011111

    private fun at(text: String) = ZonedDateTime.of(java.time.LocalDateTime.parse(text), zone)

    @Test
    fun ringsLaterTodayOrTomorrow() {
        // Thursday
        assertEquals(at("2026-12-24T23:30"), nextRing(at("2026-12-24T23:04"), 23 * 60 + 30, 0))
        assertEquals(at("2026-12-25T06:45"), nextRing(at("2026-12-24T23:04"), 405, 0))
    }

    @Test
    fun exactlyNowMeansTheNextOne() {
        assertEquals(at("2026-12-25T06:45"), nextRing(at("2026-12-24T06:45"), 405, 0))
        assertEquals(at("2026-12-28T06:45"), nextRing(at("2026-12-25T06:45"), 405, weekdays))
    }

    @Test
    fun repeatDaysSkipTheWeekend() {
        assertEquals(at("2026-12-28T06:45"), nextRing(at("2026-12-25T23:00"), 405, weekdays))
        // One day a week, a minute after it rang: a full week away.
        assertEquals(at("2027-01-01T06:45"), nextRing(at("2026-12-25T06:46"), 405, dayBit(java.time.DayOfWeek.FRIDAY)))
    }

    @Test
    fun midnightAndNoon() {
        assertEquals(at("2026-12-25T00:00"), nextRing(at("2026-12-24T23:59"), 0, 0))
        assertEquals("12:00", clockText(0))
        assertEquals("AM", halfText(0))
        assertEquals("12:05", clockText(725))
        assertEquals("PM", halfText(725))
        assertEquals("6:45 AM", timeText(at("2026-12-25T06:45")))
    }

    @Test
    fun clockChangesNeverLoseAnAlarm() {
        // 1:30 does not exist on this night in London, so it rings an hour later on the clock.
        val spring = nextRing(at("2026-03-28T23:00"), 90, 0)
        assertEquals(at("2026-03-29T02:30"), spring)
        // 6:45 is an hour closer in spring and an hour further in autumn.
        assertEquals(Duration.ofMinutes(405), Duration.between(at("2026-03-28T23:00"), nextRing(at("2026-03-28T23:00"), 405, 0)))
        assertEquals(Duration.ofMinutes(525), Duration.between(at("2026-10-24T23:00"), nextRing(at("2026-10-24T23:00"), 405, 0)))
    }

    @Test
    fun alwaysLaterAndAlwaysOnAPickedDay() {
        var now = at("2026-01-01T00:07")
        while (now.year == 2026) {
            for (days in listOf(0, 1, weekdays, 0b1100000, 0b1111111)) for (minute in listOf(0, 90, 405, 1435)) {
                val ring = nextRing(now, minute, days)
                assertTrue(ring.isAfter(now))
                assertTrue(Duration.between(now, ring) <= Duration.ofDays(7).plusHours(1))
                if (days != 0) assertTrue(days and dayBit(ring.dayOfWeek) != 0)
            }
            now = now.plusMinutes(397)
        }
    }

    @Test
    fun words() {
        assertEquals("7 h 41 m", spanText(Duration.ofMinutes(461)))
        assertEquals("8 h", spanText(Duration.ofHours(8)))
        assertEquals("18 m", spanText(Duration.ofMinutes(18)))
        assertEquals("42 s", spanText(Duration.ofSeconds(42)))
        assertEquals("Once", daysText(0))
        assertEquals("Mon to Fri", daysText(weekdays))
        assertEquals("Mon, Wed", daysText(0b101))
        val friday = at("2026-12-25T23:00")
        assertEquals("Rings on Monday", ringsText(friday, nextRing(friday, 405, weekdays)))
        assertEquals("Rings in 7 h 45 m", ringsText(friday, nextRing(friday, 405, 0)))
        assertEquals("Rings next Friday", ringsText(friday, nextRing(friday, 405, dayBit(java.time.DayOfWeek.FRIDAY))))
    }

    @Test
    fun wheelsTakeTheShortWayRound() {
        assertEquals(-2, shortestWay(1, 59, 60))
        assertEquals(2, shortestWay(59, 1, 60))
        assertEquals(0, shortestWay(7, 7, 24))
        assertEquals(12, shortestWay(6, 18, 24))
        for (from in 0 until 60) for (to in 0 until 60) {
            val way = shortestWay(from, to, 60)
            assertEquals(to, Math.floorMod(from + way, 60))
            assertTrue(way in -30..30)
        }
    }
}
