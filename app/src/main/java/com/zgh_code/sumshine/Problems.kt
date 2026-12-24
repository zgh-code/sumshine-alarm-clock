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

/**
 * Returns a problem to work out and type, whose answer is from 1 to 99.
 *
 * It never has more than one step, because it has to be fair to someone who is half asleep.
 */
fun typeProblem(random: Random): Problem = when (random.nextInt(3)) {
    0 -> {
        val a = random.nextInt(13, 50)
        val b = random.nextInt(4, 20)
        Problem("$a + $b", a + b)
    }
    1 -> {
        val a = random.nextInt(21, 60)
        val b = random.nextInt(4, 16)
        Problem("$a − $b", a - b)
    }
    else -> {
        val a = random.nextInt(3, 10)
        val b = random.nextInt(2, 6)
        Problem("$a × $b", a * b)
    }
}

/** Returns a much harder problem to type, usually with two steps, whose answer is from 1 to 999. */
fun hardProblem(random: Random): Problem = when (random.nextInt(3)) {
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

/** Returns a problem for an alarm with math. Only typed ones can be [hard]. */
private fun problem(mode: OffMode, hard: Boolean, random: Random): Problem = when {
    mode == OffMode.TAP -> tapProblem(random)
    hard -> hardProblem(random)
    else -> typeProblem(random)
}

/** Returns a problem that isn't one of the [seen] ones. */
fun freshProblem(
    mode: OffMode,
    seen: List<Problem>,
    random: Random = Random.Default,
    hard: Boolean = false,
): Problem {
    while (true) {
        val next = problem(mode, hard, random)
        if (seen.none { it.text == next.text }) return next
    }
}

/** Returns [count] different problems, or none if the alarm has no math. */
fun problemSet(
    mode: OffMode,
    count: Int,
    random: Random = Random.Default,
    hard: Boolean = false,
): List<Problem> {
    if (mode == OffMode.NORMAL) return emptyList()
    val set = LinkedHashMap<String, Problem>()
    while (set.size < count) {
        val next = problem(mode, hard, random)
        set[next.text] = next
    }
    return set.values.toList()
}
