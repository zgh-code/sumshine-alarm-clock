/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import kotlin.random.Random

/** The ways to turn off an alarm. */
enum class OffMode { NORMAL, TAP, TYPE }

/** A math problem. The [choices] are empty if the answer is typed. */
data class Problem(val text: String, val answer: Int, val choices: List<Int> = emptyList())

/** Returns an easy sum with four answers to pick from. */
fun tapProblem(random: Random): Problem {
    val add = random.nextBoolean()
    val a = if (add) random.nextInt(4, 13) else random.nextInt(9, 19)
    val b = random.nextInt(3, 9)
    val answer = if (add) a + b else a - b
    val wrong = (-4..4)
        .filter { it != 0 && answer + it >= 0 }
        .shuffled(random)
        .take(3)
        .map { answer + it }
    val sign = if (add) "+" else "−"
    return Problem("$a $sign $b", answer, (wrong + answer).shuffled(random))
}

/** Returns a harder problem whose answer is from 1 to 999. */
fun typeProblem(random: Random): Problem = when (random.nextInt(3)) {
    0 -> {
        val a = random.nextInt(11, 20)
        val b = random.nextInt(3, 10)
        val c = random.nextInt(2, 20)
        Problem("$a × $b + $c", a * b + c)
    }
    1 -> {
        val a = random.nextInt(51, 100)
        val b = random.nextInt(14, 49)
        Problem("$a − $b", a - b)
    }
    else -> {
        val a = random.nextInt(6, 13)
        val b = random.nextInt(4, 10)
        val c = random.nextInt(2, 20)
        Problem("$a × $b − $c", a * b - c)
    }
}

/** Returns [count] different problems, or none if the alarm has no math. */
fun problemSet(mode: OffMode, count: Int, random: Random = Random.Default): List<Problem> {
    if (mode == OffMode.NORMAL) return emptyList()
    val set = LinkedHashMap<String, Problem>()
    while (set.size < count) {
        val next = if (mode == OffMode.TAP) tapProblem(random) else typeProblem(random)
        set[next.text] = next
    }
    return set.values.toList()
}
