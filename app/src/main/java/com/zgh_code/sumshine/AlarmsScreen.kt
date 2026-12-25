/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/** Returns the name of a way to turn off an alarm. */
fun modeText(mode: OffMode): String = when (mode) {
    OffMode.NORMAL -> "Normal"
    OffMode.TAP -> "Tap math"
    OffMode.TYPE -> "Type math"
}

/** What the alarms page can ask the rest of the app to do. */
class AlarmActions(
    val add: () -> Unit,
    val open: (Alarm) -> Unit,
    val openBedtime: () -> Unit,
    val hold: (Alarm) -> Unit,
    val turn: (Alarm, Boolean) -> Unit,
    val nap: () -> Unit,
    val cancelNap: () -> Unit,
    val holdNap: () -> Unit,
    val endSnooze: () -> Unit,
    val awake: () -> Unit,
)

/** The alarms page: bedtime on top, other alarms below, and a nap card if it is switched on. */
@Composable
fun AlarmsPane(store: Store, picked: Int?, actions: AlarmActions, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val now by rememberNow()
    val millis = now.toMillis()
    val alarms = others(store.alarms)
    val bedtime = store.bedtime
    val snoozing = store.snoozeAt > millis
    val trouble = Troubles.first(context, store.alarms.any { it.on } || store.napAt > millis || snoozing)
    val tall = 168.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)

    LazyVerticalGrid(
        GridCells.Fixed(2),
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = BAR_SPACE + 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Words("Alarms", Modifier.weight(1f), size = 38, weight = FontWeight.Bold)
                Press(
                    actions.add, Modifier.size(48.dp).semantics { contentDescription = "Add alarm" },
                    align = Alignment.CenterEnd,
                ) {
                    val ink = C.accent
                    Canvas(Modifier.size(32.dp)) {
                        val a = size.width * 0.18f
                        val b = size.width * 0.82f
                        val mid = size.width / 2
                        drawLine(ink, Offset(a, mid), Offset(b, mid), 3.dp.toPx(), StrokeCap.Round)
                        drawLine(ink, Offset(mid, a), Offset(mid, b), 3.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
        if (trouble != null) {
            item(key = "trouble", span = { GridItemSpan(maxLineSpan) }) {
                NoteCard(trouble.short, "Fix") { trouble.fix(context) }
            }
        }
        if (snoozing) {
            item(key = "snooze", span = { GridItemSpan(maxLineSpan) }) {
                NoteCard("Snoozed until ${timeText(store.snoozeAt.toTime())}", "Turn off", actions.endSnooze)
            }
        }
        if (store.asked) {
            item(key = "awake", span = { GridItemSpan(maxLineSpan) }) {
                NoteCard("Still awake?", "I'm up", actions.awake)
            }
        }
        item(key = "bedtime", span = { GridItemSpan(maxLineSpan) }) {
            BedtimeCard(bedtime, store.sleep, now, actions)
        }
        items(alarms, key = { it.id }) { alarm ->
            val moving = Modifier.animateItem(
                fadeInSpec = tween(500),
                placementSpec = tween(700, easing = FastOutSlowInEasing),
                fadeOutSpec = tween(350),
            )
            SmallCard(alarm, now, picked == alarm.id, actions, moving.height(tall))
        }
        // A nap that is already running stays in sight even if the card is switched off.
        if (store.napCard || store.napAt > millis) {
            item(key = "nap") {
                NapCard(
                    store, actions,
                    Modifier.animateItem(placementSpec = tween(700, easing = FastOutSlowInEasing)).height(tall),
                )
            }
        }
    }
}

private fun daysLine(alarm: Alarm, now: ZonedDateTime): String =
    if (alarm.skipping(now)) {
        "Skips " + alarm.skip.toTime().dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    } else {
        daysText(alarm.days)
    }

/** The card for the alarm set on the Bedtime page. */
@Composable
private fun BedtimeCard(alarm: Alarm, sleep: Sleep, now: ZonedDateTime, actions: AlarmActions) {
    val fill by animateColorAsState(if (alarm.on) C.accent else C.panel, tween(500), label = "bedtime")
    val ink by animateColorAsState(if (alarm.on) C.onAccent else C.muted, tween(500), label = "bedtimeInk")
    Press(
        actions.openBedtime, Modifier.fillMaxWidth(), fill = fill, clickLabel = "Open Bedtime",
        holdLabel = "More options", onHold = { actions.hold(alarm) }, align = Alignment.TopStart,
    ) {
        BoxWithConstraints(Modifier.padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)) {
            val size = ((maxWidth - 64.dp) / 2.6f).coerceAtMost(110.dp)
            Column {
                Words(
                    "Bedtime ${clockText(sleep.bed)} ${halfText(sleep.bed)}",
                    size = 18, weight = FontWeight.SemiBold, color = ink,
                )
                TimeFigures(alarm.minute, size, 32.dp, Modifier.padding(top = 14.dp, bottom = 10.dp), ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Words(
                        "${lengthText(sleep.length)} of sleep, ${daysLine(alarm, now)}", Modifier.weight(1f),
                        weight = FontWeight.SemiBold, color = ink, maxLines = 2,
                    )
                    Flip(alarm.on, "Bedtime alarm", onAccent = true) { actions.turn(alarm, it) }
                }
            }
        }
    }
}

@Composable
private fun SmallCard(alarm: Alarm, now: ZonedDateTime, picked: Boolean, actions: AlarmActions, modifier: Modifier) {
    val shade by animateFloatAsState(if (alarm.on) 1f else 0.62f, tween(450), label = "shade")
    Press(
        { actions.open(alarm) }, modifier.fillMaxWidth(), fill = C.panel, edge = if (picked) C.accent else null,
        shape = Soft, clickLabel = "Edit", holdLabel = "More options",
        onHold = { actions.hold(alarm) }, align = Alignment.TopStart,
    ) {
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 6.dp)) {
            Column(Modifier.graphicsLayer { alpha = shade }) {
                TimeFigures(alarm.minute, 46.dp, 19.dp, Modifier.padding(bottom = 8.dp))
                if (alarm.name.isNotBlank()) Words(alarm.name, size = 16, color = C.muted, maxLines = 1)
                Words(daysLine(alarm, now), size = 16, color = C.muted, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Words(modeText(alarm.mode), Modifier.weight(1f), size = 15, weight = FontWeight.SemiBold, maxLines = 1)
                Flip(alarm.on, "Alarm on") { actions.turn(alarm, it) }
            }
        }
    }
}

/** A large time with a small AM or PM on the same baseline. */
@Composable
fun TimeFigures(minute: Int, size: Dp, half: Dp, modifier: Modifier = Modifier, color: Color = C.ink) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(half / 4), verticalAlignment = Alignment.Bottom) {
        Figures(clockText(minute), size, color = color)
        Figures(halfText(minute), half, color = color, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun NapCard(store: Store, actions: AlarmActions, modifier: Modifier) {
    val now by rememberNow(seconds = store.napAt != 0L)
    val napping = store.napAt > now.toMillis()
    Press(
        actions.holdNap, modifier.fillMaxWidth(), fill = C.bg, edge = C.line, shape = Soft,
        clickLabel = "Change nap length", onHold = actions.holdNap, align = Alignment.TopStart,
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Words("Nap", size = 26, weight = FontWeight.Bold)
            Words(
                if (napping) "Up at ${timeText(store.napAt.toTime())}" else "${store.napMinutes} min",
                size = 16, color = C.muted, maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                if (napping) "Cancel, ${spanText(Duration.between(now, store.napAt.toTime()))}" else "Start",
                Modifier.fillMaxWidth().height(48.dp),
                fill = C.track, size = if (napping) 15 else 17, onClick = if (napping) actions.cancelNap else actions.nap,
            )
        }
    }
}
