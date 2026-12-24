/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProblemsTest {
    /** Works out the printed text by itself, multiplication first, to check the stored answer. */
    private fun solve(text: String): Int {
        val parts = text.split(" ")
        var total = 0
        var sign = 1
        var i = 0
        while (i < parts.size) {
            var value = parts[i].toInt()
            while (i + 1 < parts.size && parts[i + 1] == "×") {
                value *= parts[i + 2].toInt()
                i += 2
            }
            total += sign * value
            if (i + 1 < parts.size) sign = if (parts[i + 1] == "+") 1 else -1
            i += 2
        }
        return total
    }

    @Test
    fun tapProblemsAreRightAndHaveFourDifferentAnswers() {
        repeat(20_000) { seed ->
            val p = tapProblem(Random(seed))
            assertEquals(p.text, solve(p.text), p.answer)
            assertEquals(p.text, 4, p.choices.toSet().size)
            assertEquals(p.text, 1, p.choices.count { it == p.answer })
            assertTrue(p.text, p.choices.all { it >= 0 })
        }
    }

    @Test
    fun typeProblemsAreRightAndHaveOneStep() {
        repeat(20_000) { seed ->
            val p = typeProblem(Random(seed))
            assertEquals(p.text, solve(p.text), p.answer)
            assertTrue(p.text, p.answer in 1..99)
            assertEquals(p.text, 3, p.text.split(" ").size)
        }
    }

    @Test
    fun hardProblemsAreRightAndFitTheKeypad() {
        repeat(20_000) { seed ->
            val p = hardProblem(Random(seed))
            assertEquals(p.text, solve(p.text), p.answer)
            assertTrue(p.text, p.answer in 1..999)
        }
    }

    @Test
    fun onlyTypedProblemsCanBeHard() {
        fun steps(mode: OffMode, hard: Boolean) =
            problemSet(mode, 50, Random(1), hard).maxOf { it.text.split(" ").size }
        assertEquals(5, steps(OffMode.TYPE, true))
        assertEquals(3, steps(OffMode.TYPE, false))
        assertEquals(3, steps(OffMode.TAP, true))
    }

    @Test
    fun freshProblemsAreNotOnesAlreadySeen() {
        repeat(5_000) { seed ->
            for (mode in listOf(OffMode.TAP, OffMode.TYPE)) {
                val set = problemSet(mode, 5, Random(seed))
                val next = freshProblem(mode, set, Random(seed))
                assertTrue(next.text, set.none { it.text == next.text })
                assertEquals(next.text, if (mode == OffMode.TAP) 4 else 0, next.choices.size)
            }
        }
    }

    @Test
    fun setsHaveTheRightSizeAndNoRepeats() {
        assertEquals(0, problemSet(OffMode.NORMAL, 3).size)
        repeat(500) { seed ->
            for (mode in listOf(OffMode.TAP, OffMode.TYPE)) for (count in listOf(1, 2, 3, 5)) {
                assertEquals(count, problemSet(mode, count, Random(seed)).map { it.text }.toSet().size)
            }
        }
    }
}
