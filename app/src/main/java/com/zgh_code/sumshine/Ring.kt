/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The alarm that is ringing now, shared by [RingService] and [RingActivity]. */
object Ring {
    const val NAP_ID = -2

    var active by mutableStateOf(false)
        private set
    var kind by mutableIntStateOf(Alarms.WAKE)
        private set
    var alarm by mutableStateOf(Alarm())
        private set
    var problems by mutableStateOf(emptyList<Problem>())
        private set
    var solved by mutableIntStateOf(0)

    val isNap: Boolean get() = alarm.id == NAP_ID

    /** Whether the main app is on screen, when Android will not open the alarm by itself. */
    var appVisible = false

    /** Starts a ring with fresh problems. */
    fun begin(store: Store, kind: Int, alarm: Alarm) {
        this.kind = kind
        load(store, alarm)
        active = true
    }

    /** Sets up fresh problems without ringing, for turning off a snooze early. */
    fun load(store: Store, alarm: Alarm) {
        this.alarm = alarm
        val count = if (alarm.mode == OffMode.TYPE) store.typeProblems else store.tapProblems
        problems = problemSet(alarm.mode, count, hard = store.hardType)
        solved = 0
    }

    /** Swaps the problem on screen for a new one, and keeps the ones already solved. */
    fun swap() {
        val next = freshProblem(alarm.mode, problems)
        problems = problems.mapIndexed { i, old -> if (i == solved) next else old }
    }

    /** Ends the ring. */
    fun end() {
        active = false
    }
}
