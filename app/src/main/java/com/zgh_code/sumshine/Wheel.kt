/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val ROW = 44.dp

/** A time picker where rolling the hours past 12 flips AM and PM, as on a real clock. */
@Composable
fun TimeWheel(minute: Int, live: () -> Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(ROW * 5), contentAlignment = Alignment.Center) {
        Column {
            Box(Modifier.fillMaxWidth().height(2.dp).background(C.line))
            Spacer(Modifier.height(ROW - 4.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(C.line))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Wheel(
                "Hour", 24, minute / 60, { live() / 60 }, wrap = true,
                text = { if (it % 12 == 0) "12" else "${it % 12}" },
            ) { onChange(it * 60 + live() % 60) }
            Wheel(
                "Minute", 60, minute % 60, { live() % 60 }, wrap = true,
                text = { it.toString().padStart(2, '0') },
            ) { onChange(live() / 60 * 60 + it) }
            Wheel(
                "AM or PM", 2, minute / 720, { live() / 720 }, wrap = false,
                text = { if (it == 0) "AM" else "PM" },
            ) { onChange(live() % 720 + it * 720) }
        }
    }
}

/**
 * One wheel, which can be dragged, flung or tapped.
 *
 * [value] is what was last drawn, while [live] reads the value at this instant. Comparing against
 * [live] stops a fast spin from being pulled back by a late redraw.
 */
@Composable
private fun Wheel(
    name: String,
    count: Int,
    value: Int,
    live: () -> Int,
    wrap: Boolean,
    text: (Int) -> String,
    onChange: (Int) -> Unit,
) {
    var position by remember { mutableFloatStateOf(value.toFloat()) }
    var moving by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val change by rememberUpdatedState(onChange)
    val saved by rememberUpdatedState(live)
    val rowPx = with(LocalDensity.current) { ROW.toPx() }

    fun stepAt(at: Float): Int {
        val step = at.roundToInt()
        return if (wrap) Math.floorMod(step, count) else step.coerceIn(0, count - 1)
    }

    fun moveTo(next: Float) {
        position = if (wrap) next else next.coerceIn(-0.4f, count - 0.6f)
        val step = stepAt(position)
        if (step != saved()) change(step)
    }

    fun rollTo(row: Int, time: Int) {
        val rest = (if (wrap) row else row.coerceIn(0, count - 1)).toFloat()
        moving?.cancel()
        moving = scope.launch {
            animate(position, rest, animationSpec = tween(time, easing = LinearOutSlowInEasing)) { at, _ -> moveTo(at) }
        }
    }

    // The time was changed elsewhere, so roll to match it.
    LaunchedEffect(value) {
        val at = stepAt(position)
        val way = if (wrap) shortestWay(at, saved(), count) else saved() - at
        if (way != 0) {
            moving?.cancel()
            val rest = position.roundToInt() + way.toFloat()
            if (text(at) == text(saved())) {
                // Nothing to show for a move such as 6 AM to 6 PM, so skip the spin.
                position = rest
            } else {
                moving = scope.launch {
                    animate(position, rest, animationSpec = tween(900, easing = FastOutSlowInEasing)) { v, _ ->
                        position = v
                    }
                }
            }
        }
    }

    val middle by remember { derivedStateOf { position.roundToInt() } }
    Box(
        Modifier
            .width(84.dp)
            .height(ROW * 5)
            .clipToBounds()
            .semantics {
                contentDescription = name
                stateDescription = text(value)
                customActions = listOf(
                    CustomAccessibilityAction("Next") {
                        rollTo(position.roundToInt() + 1, 300)
                        true
                    },
                    CustomAccessibilityAction("Previous") {
                        rollTo(position.roundToInt() - 1, 300)
                        true
                    },
                )
            }
            .draggable(
                state = rememberDraggableState { moveTo(position - it / rowPx) },
                orientation = Orientation.Vertical,
                onDragStarted = { moving?.cancel() },
                onDragStopped = { speed -> rollTo((position - speed / rowPx * 0.26f).roundToInt(), 1000) },
            )
            .pointerInput(Unit) {
                detectTapGestures(onTap = { rollTo(position.roundToInt() + ((it.y / rowPx).toInt() - 2), 500) })
            }
    ) {
        for (row in middle - 3..middle + 3) {
            if (!wrap && row !in 0 until count) continue
            key(row) {
                Box(
                    Modifier.width(84.dp).height(ROW).graphicsLayer {
                        val off = row - position
                        translationY = (off + 2) * rowPx
                        rotationX = off * -17f
                        alpha = (1f - 0.31f * abs(off)).coerceIn(0.08f, 1f)
                        val scale = 1.12f - 0.1f * abs(off).coerceAtMost(2f)
                        scaleX = scale
                        scaleY = scale
                    },
                    contentAlignment = Alignment.Center,
                ) { Figures(text(Math.floorMod(row, count)), 27.dp, weight = FontWeight.SemiBold) }
            }
        }
    }
}
