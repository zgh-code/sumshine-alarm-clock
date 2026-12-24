/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The Bedtime page, which edits the same alarm as the top card on the alarms page. */
@Composable
fun BedtimeScreen(
    store: Store,
    wide: Boolean,
    onTurn: (Alarm, Boolean) -> Unit,
    onReminder: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val alarm = store.bedtime
    val saved = store.sleep
    // The dial moves this copy, so the alarm is only scheduled again once the finger rests.
    var sleep by remember(saved) { mutableStateOf(saved) }
    val latest by rememberUpdatedState(sleep)
    fun commit() {
        val want = latest
        if (want == store.sleep) return
        store.setBed(want.bed)
        Alarms.change(context, store.bedtime.copy(minute = want.wake))
    }
    LaunchedEffect(sleep) {
        delay(350)
        commit()
    }
    DisposableEffect(Unit) { onDispose { commit() } }
    BackHandler { onBack() }

    fun change(edit: Alarm.() -> Alarm) {
        commit()
        Alarms.change(context, store.bedtime.edit())
    }

    val shade by animateFloatAsState(if (alarm.on) 1f else 0.6f, tween(500), label = "shade")
    val head: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Words("Bedtime", Modifier.weight(1f), size = 38, weight = FontWeight.Bold)
            Flip(alarm.on, "Bedtime alarm") {
                commit()
                onTurn(store.bedtime, it)
            }
        }
    }
    val dial: @Composable (Modifier) -> Unit = { modifier ->
        SleepDial(sleep, modifier.graphicsLayer { alpha = shade }) { sleep = it }
    }
    val controls: @Composable () -> Unit = {
        Controls(store, alarm, sleep, { sleep }, { sleep = it }, ::change, onReminder)
    }

    if (wide) {
        Row(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = BAR_SPACE),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                head()
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    dial(Modifier.sizeIn(maxWidth = 440.dp, maxHeight = 440.dp).aspectRatio(1f))
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(C.line))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 24.dp)) {
                    controls()
                }
            }
        }
    } else {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = BAR_SPACE + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            head()
            Spacer(Modifier.height(12.dp))
            dial(Modifier.widthIn(max = 344.dp).aspectRatio(1f))
            Spacer(Modifier.height(20.dp))
            controls()
        }
    }
}

private const val NONE = ""
private const val BED = "bed"
private const val WAKE = "wake"

@Composable
private fun Controls(
    store: Store,
    alarm: Alarm,
    sleep: Sleep,
    live: () -> Sleep,
    onSleep: (Sleep) -> Unit,
    change: (Alarm.() -> Alarm) -> Unit,
    onReminder: (Boolean) -> Unit,
) {
    var wheel by rememberSaveable { mutableStateOf(NONE) }
    var more by rememberSaveable { mutableStateOf(false) }
    var open by rememberSaveable { mutableStateOf("") }
    fun toggle(name: String) { open = if (open == name) "" else name }

    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TimeButton("Asleep by", sleep.bed, wheel == BED, Modifier.weight(1f)) {
                wheel = if (wheel == BED) NONE else BED
            }
            Box(Modifier.width(1.dp).height(58.dp).background(C.line))
            TimeButton("Wake up at", sleep.wake, wheel == WAKE, Modifier.weight(1f).padding(start = 18.dp)) {
                wheel = if (wheel == WAKE) NONE else WAKE
            }
        }
        Reveal(wheel == BED) {
            TimeWheel(sleep.bed, { live().bed }, { onSleep(live().copy(bed = it)) })
        }
        Reveal(wheel == WAKE) {
            TimeWheel(sleep.wake, { live().wake }, { onSleep(live().copy(wake = it)) })
        }
        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .clickable(onClickLabel = "Show options", role = Role.Button) { more = !more }
                .semantics { stateDescription = if (more) "Open" else "Closed" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Words("${daysText(alarm.days)}, ${modeText(alarm.mode)}", Modifier.weight(1f), size = 18, maxLines = 1)
            Chevron(more)
        }
        Reveal(more) {
            Column(Modifier.padding(top = 4.dp)) {
                DayPicker(alarm.days, C.panel) { bit -> change { copy(days = days xor bit) } }
                Spacer(Modifier.height(12.dp))
                Panel {
                    OptionRow("Turn off with", modeText(alarm.mode), open == "mode", { toggle("mode") }) {
                        Choices(OffMode.entries.map { modeText(it) }, alarm.mode.ordinal) {
                            change { copy(mode = OffMode.entries[it]) }
                        }
                    }
                    Line()
                    OptionRow("Sound", alarm.soundName, open == "sound", { toggle("sound") }) {
                        SoundPicker(alarm.soundUri) { uri, name -> change { copy(soundUri = uri, soundName = name) } }
                    }
                    Line()
                    SwitchRow("Snooze, ${store.snoozeMinutes} min", alarm.snooze) { on -> change { copy(snooze = on) } }
                    Line()
                    SwitchRow("Remind me at bedtime", store.bedReminder, onReminder)
                }
            }
        }
    }
}

@Composable
private fun Chevron(open: Boolean) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(500, easing = FastOutSlowInEasing), label = "turn")
    val ink = C.ink
    Canvas(Modifier.size(20.dp).graphicsLayer { rotationZ = turn }) {
        val u = size.width / 20f
        drawLine(ink, Offset(3f * u, 7f * u), Offset(10f * u, 14f * u), 2.2f * u, StrokeCap.Round)
        drawLine(ink, Offset(10f * u, 14f * u), Offset(17f * u, 7f * u), 2.2f * u, StrokeCap.Round)
    }
}

@Composable
private fun TimeButton(label: String, minute: Int, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClickLabel = "Change", role = Role.Button, onClick = onClick).padding(vertical = 6.dp)) {
        Words(label, size = 16, weight = FontWeight.SemiBold, color = if (open) C.accent else C.muted)
        TimeFigures(minute, 40.dp, 20.dp, Modifier.padding(top = 6.dp))
    }
}

/** The distance from the middle to the ring, on a dial 340 units wide. */
private const val RING = 128f

private enum class Grab { BED, WAKE, BOTH }

/** Converts minutes past midnight to an angle, with midnight at the top. */
private fun turn(minute: Float): Float = minute / DAY_MINUTES * 2f * PI.toFloat() - PI.toFloat() / 2f

/**
 * A 24 hour ring with midnight at the top.
 *
 * Dragging the moon moves bedtime, the sun moves the wake time, and the bar between them moves
 * the whole night.
 */
@Composable
private fun SleepDial(sleep: Sleep, modifier: Modifier, onChange: (Sleep) -> Unit) {
    val now by rememberUpdatedState(sleep)
    val change by rememberUpdatedState(onChange)

    fun moveTo(next: Sleep) {
        if (next != now) change(next)
    }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val small = with(density) { 14.dp.toSp() }
    val words = remember(small) {
        listOf("midnight", "noon").map {
            measurer.measure(it, TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = small))
        }
    }

    Box(
        modifier
            .semantics {
                contentDescription = "Bedtime dial"
                stateDescription = "Asleep by ${clockText(sleep.bed)} ${halfText(sleep.bed)}, " +
                    "wake up at ${clockText(sleep.wake)} ${halfText(sleep.wake)}, ${lengthText(sleep.length)}"
                customActions = listOf(
                    CustomAccessibilityAction("Sleep 15 minutes earlier") { moveTo(now.moveBed(-15)); true },
                    CustomAccessibilityAction("Sleep 15 minutes later") { moveTo(now.moveBed(15)); true },
                    CustomAccessibilityAction("Wake 15 minutes earlier") { moveTo(now.moveWake(-15)); true },
                    CustomAccessibilityAction("Wake 15 minutes later") { moveTo(now.moveWake(15)); true },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val unit = size.width / 340f
                    val middle = Offset(size.width / 2f, size.height / 2f)
                    fun angle(at: Offset) = atan2(at.y - middle.y, at.x - middle.x)
                    fun reach(minute: Int): Float {
                        val a = turn(minute.toFloat())
                        return hypot(
                            down.position.x - middle.x - RING * unit * cos(a),
                            down.position.y - middle.y - RING * unit * sin(a),
                        )
                    }
                    val out = hypot(down.position.x - middle.x, down.position.y - middle.y) / unit
                    if (out < 92f || out > 168f) return@awaitEachGesture

                    val start = now
                    val toBed = reach(start.bed)
                    val toWake = reach(start.wake)
                    val grab = when {
                        minOf(toBed, toWake) > 36f * unit -> Grab.BOTH
                        toBed < toWake -> Grab.BED
                        else -> Grab.WAKE
                    }
                    down.consume()
                    var last = angle(down.position)
                    // In minutes, and free to go round more than once.
                    var moved = 0f
                    drag(down.id) {
                        val next = angle(it.position)
                        var step = next - last
                        if (step > PI) step -= 2f * PI.toFloat()
                        if (step < -PI) step += 2f * PI.toFloat()
                        last = next
                        moved += step / (2f * PI.toFloat()) * DAY_MINUTES
                        moveTo(
                            when (grab) {
                                Grab.BED -> start.moveBed(stepFrom(start.bed, moved))
                                Grab.WAKE -> start.moveWake(stepFrom(start.wake, moved))
                                Grab.BOTH -> start.moveBoth(stepFrom(start.bed, moved))
                            }
                        )
                        it.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / 340f
            val middle = Offset(size.width / 2f, size.height / 2f)
            fun spot(minute: Float, radius: Float): Offset {
                val a = turn(minute)
                return Offset(middle.x + radius * u * cos(a), middle.y + radius * u * sin(a))
            }

            drawCircle(C.panel, RING * u, middle, style = Stroke(26f * u))
            drawArc(
                C.accent, sleep.bed / 4f - 90f, sleep.length / 4f, false,
                Offset(middle.x - RING * u, middle.y - RING * u), Size(RING * 2 * u, RING * 2 * u), style = Stroke(26f * u),
            )
            drawText(words[0], C.muted, Offset(middle.x - words[0].size.width / 2f, middle.y - 90f * u))
            drawText(
                words[1], C.muted,
                Offset(middle.x - words[1].size.width / 2f, middle.y + 90f * u - words[1].size.height),
            )
            handle(spot(sleep.bed.toFloat(), RING), sleep.bed / 4f, u) { moon(C.bg) }
            handle(spot(sleep.wake.toFloat(), RING), sleep.wake / 4f, u) { sunup(C.bg) }
        }
        Figures(lengthText(sleep.length), if (sleep.length % 60 == 0) 64.dp else 42.dp)
    }
}

/** Draws a grip that turns with the ring while the [picture] on it stays upright. */
private fun DrawScope.handle(at: Offset, degrees: Float, u: Float, picture: DrawScope.() -> Unit) {
    rotate(degrees, at) {
        drawRoundRect(C.ink, Offset(at.x - 16f * u, at.y - 20f * u), Size(32f * u, 40f * u), CornerRadius(10f * u))
    }
    val half = 11f * u
    inset(at.x - half, at.y - half, size.width - at.x - half, size.height - at.y - half) { picture() }
}
