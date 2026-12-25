/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.content.Context
import android.content.Intent
import android.graphics.Color as SystemColor
import android.media.AudioManager
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** The ringing alarm, shown over the lock screen if the phone is locked. */
class RingActivity : ComponentActivity() {
    /** Whether this is a snooze being turned off early, with the same problems but no sound. */
    private var early by mutableStateOf(false)
    private var ending by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AudioManager.STREAM_ALARM
        val dark = SystemBarStyle.dark(SystemColor.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        early = intent.getBooleanExtra(EARLY, false) && !Ring.active

        setContent {
            SumshineTheme(Store.get(this)) {
                BackHandler { if (early) finishAndRemoveTask() }
                LaunchedEffect(Ring.active, ending, early) {
                    if (ending.isNotEmpty()) {
                        delay(2200)
                        finishAndRemoveTask()
                    } else if (!Ring.active && !early) {
                        finishAndRemoveTask()
                    }
                }
                Crossfade(ending, animationSpec = tween(600), label = "ending") { word ->
                    if (word.isEmpty()) {
                        RingScreen(Store.get(this), early, ::turnedOff, ::snooze)
                    } else {
                        EndScreen(word)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        early = intent.getBooleanExtra(EARLY, false) && !Ring.active
        ending = ""
    }

    private fun turnedOff() {
        if (ending.isNotEmpty()) return
        if (early) {
            Alarms.clearSnooze(this)
            Alarms.done(this, Ring.alarm)
            finishAndRemoveTask()
        } else {
            startService(RingService.intent(this, RingService.STOP))
        }
    }

    private fun snooze() {
        if (ending.isNotEmpty()) return
        ending = "Back in ${Store.get(this).snoozeMinutes} min."
        startService(RingService.intent(this, RingService.SNOOZE))
    }

    companion object {
        private const val EARLY = "early"

        fun intent(context: Context, early: Boolean = false): Intent =
            Intent(context, RingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .putExtra(EARLY, early)
    }
}

@Composable
private fun EndScreen(word: String) {
    BoxWithConstraints(Modifier.fillMaxSize().page().safeDrawingPadding(), Alignment.Center) {
        Figures(word, ((maxWidth - 56.dp) / (word.length * 0.62f)).coerceAtMost(88.dp), color = C.accent)
    }
}

@Composable
private fun RingScreen(store: Store, early: Boolean, onOff: () -> Unit, onSnooze: () -> Unit) {
    val canSnooze = !early && Ring.alarm.snooze
    val snooze: @Composable () -> Unit = {
        if (canSnooze) {
            TextButton("Snooze ${store.snoozeMinutes} min", Modifier.fillMaxWidth().height(64.dp), size = 20, onClick = onSnooze)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().page().safeDrawingPadding()) {
        val wide = maxWidth >= 640.dp
        when (Ring.alarm.mode) {
            OffMode.NORMAL -> NormalOff(wide, maxWidth, snooze, onOff)
            OffMode.TAP -> TapOff(wide, maxWidth, store.swapWrong, snooze, onOff)
            OffMode.TYPE -> TypeOff(wide, maxWidth, snooze, onOff)
        }
    }
}

private val DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)

@Composable
private fun NormalOff(wide: Boolean, width: Dp, snooze: @Composable () -> Unit, onOff: () -> Unit) {
    val now by rememberNow()
    val half = if (wide) width / 2 else width
    val time: @Composable () -> Unit = {
        Column {
            Words(now.format(DATE), size = 21, weight = FontWeight.SemiBold, color = C.muted)
            TimeFigures(
                now.hour * 60 + now.minute, ((half - 130.dp) / 2.6f).coerceAtMost(140.dp), 32.dp,
                Modifier.padding(top = 16.dp, bottom = 18.dp),
            )
            Words(Ring.alarm.name.ifBlank { "Alarm" }, size = 26, weight = FontWeight.SemiBold)
        }
    }
    val stop: @Composable (Modifier) -> Unit = { modifier ->
        Press(onOff, modifier, fill = C.accent, shape = Soft) {
            Figures("Stop", 68.dp, color = C.onAccent)
        }
    }
    if (wide) {
        Row(Modifier.fillMaxSize().padding(36.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                time()
                Box(Modifier.padding(end = 36.dp)) { snooze() }
            }
            stop(Modifier.weight(1f).padding(start = 36.dp).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize().padding(28.dp)) {
            Spacer(Modifier.height(24.dp))
            time()
            Spacer(Modifier.weight(1f))
            stop(Modifier.fillMaxWidth().weight(2f))
            Spacer(Modifier.height(16.dp))
            snooze()
        }
    }
}

@Composable
private fun RingTop() {
    val now by rememberNow()
    val total = Ring.problems.size
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Words(
            if (total > 1) {
                "Problem ${(Ring.solved + 1).coerceAtMost(total)} of $total"
            } else {
                Ring.alarm.name.ifBlank { "Alarm" }
            },
            Modifier.weight(1f), size = 18, weight = FontWeight.SemiBold, color = C.muted, maxLines = 1,
        )
        Words(timeText(now), size = 18, weight = FontWeight.SemiBold, color = C.muted)
    }
}

/** Content that shakes sideways each time [count] goes up. */
@Composable
private fun Shaken(count: Int, content: @Composable () -> Unit) {
    val x = remember { Animatable(0f) }
    LaunchedEffect(count) {
        if (count == 0) return@LaunchedEffect
        for (to in listOf(12f, -10f, 7f, -4f, 0f)) x.animateTo(to, tween(80))
    }
    Box(Modifier.offset(x.value.dp, 0.dp)) { content() }
}

@Composable
private fun Question(text: String, size: Dp, wrong: Int) {
    Shaken(wrong) { Figures(text, size) }
}

private fun questionSize(text: String, width: Dp, most: Dp): Dp =
    (width / (text.length * 0.51f)).coerceAtMost(most)

@Composable
private fun TapOff(
    wide: Boolean,
    width: Dp,
    swapWrong: Boolean,
    snooze: @Composable () -> Unit,
    onOff: () -> Unit,
) {
    val problem = Ring.problems.getOrNull(Ring.solved) ?: return
    var misses by remember(Ring.solved) { mutableIntStateOf(0) }
    var wrong by remember(problem) { mutableStateOf(setOf<Int>()) }
    val view = LocalView.current

    fun pick(answer: Int) {
        if (answer == problem.answer) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            if (Ring.solved + 1 >= Ring.problems.size) onOff() else Ring.solved += 1
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            misses += 1
            if (swapWrong) Ring.swap() else wrong = wrong + answer
        }
    }

    val inner = (if (wide) width / 2 else width) - 56.dp
    val question: @Composable () -> Unit = {
        Column {
            Question(problem.text, questionSize(problem.text, inner, 112.dp), misses)
            Words(
                when {
                    misses == 0 -> "Tap the answer"
                    swapWrong -> "Not that one. Here's a new one."
                    else -> "Not that one. Try again."
                },
                Modifier.padding(top = 20.dp).semantics { liveRegion = LiveRegionMode.Polite },
                size = 19, color = C.muted,
            )
        }
    }
    val answers: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            problem.choices.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { answer ->
                        val out = answer in wrong
                        Press(
                            { pick(answer) }, Modifier.weight(1f).fillMaxHeight(),
                            fill = if (out) C.bg else C.panel, edge = if (out) C.line else null,
                            shape = Soft, enabled = !out,
                        ) { Figures("$answer", 54.dp, color = if (out) C.track else C.ink) }
                    }
                }
            }
        }
    }
    RingLayout(wide, question, answers, snooze)
}

private val KEYS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "Delete", "0", "Enter")

@Composable
private fun TypeOff(wide: Boolean, width: Dp, snooze: @Composable () -> Unit, onOff: () -> Unit) {
    val problem = Ring.problems.getOrNull(Ring.solved) ?: return
    var typed by remember(problem) { mutableStateOf("") }
    var wrong by remember(problem) { mutableIntStateOf(0) }
    val view = LocalView.current

    fun press(key: String) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        when (key) {
            "Delete" -> typed = typed.dropLast(1)
            "Enter" -> when {
                typed.isEmpty() -> Unit
                typed.toInt() == problem.answer -> {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    if (Ring.solved + 1 >= Ring.problems.size) onOff() else Ring.solved += 1
                }
                else -> {
                    view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                    typed = ""
                    wrong += 1
                }
            }
            else -> if (typed.length < 3) typed += key
        }
    }

    val inner = (if (wide) width / 2 else width) - 56.dp
    val question: @Composable () -> Unit = {
        Column {
            Question(problem.text, questionSize(problem.text, inner, if (wide) 88.dp else 78.dp), wrong)
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp).height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).semantics { contentDescription = "Your answer $typed" }) {
                    Figures(typed, 52.dp, color = C.accent)
                }
                Words(
                    if (wrong > 0 && typed.isEmpty()) "Not it. Try again." else "Type the answer",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, size = 18, color = C.muted,
                )
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp).background(C.accent))
        }
    }
    val keypad: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            KEYS.chunked(3).forEach { line ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    line.forEach { key ->
                        val enter = key == "Enter"
                        Press(
                            { press(key) }, Modifier.weight(1f).fillMaxHeight(),
                            fill = if (enter) C.accent else C.panel, shape = Soft,
                        ) {
                            if (key.length > 1) {
                                Words(
                                    key, size = 18, weight = FontWeight.SemiBold,
                                    color = if (enter) C.onAccent else C.ink, maxLines = 1,
                                )
                            } else {
                                Figures(key, if (wide) 44.dp else 34.dp, weight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
    RingLayout(wide, question, keypad, snooze)
}

/** A problem and its buttons, side by side on a wide screen so that nothing crosses the fold. */
@Composable
private fun RingLayout(
    wide: Boolean,
    question: @Composable () -> Unit,
    buttons: @Composable (Modifier) -> Unit,
    snooze: @Composable () -> Unit,
) {
    if (wide) {
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(36.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                RingTop()
                question()
                Box(Modifier.fillMaxWidth().height(64.dp)) { snooze() }
            }
            buttons(Modifier.weight(1f).fillMaxHeight().padding(36.dp))
        }
    } else {
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp)) {
            RingTop()
            Spacer(Modifier.height(36.dp))
            question()
            Spacer(Modifier.height(24.dp))
            buttons(Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(14.dp))
            snooze()
        }
    }
}

/** Turns off a snooze, asking for the math first if the alarm has any. */
fun endSnooze(context: Context) {
    val store = Store.get(context)
    val alarm = store.snoozed
    if (alarm.mode == OffMode.NORMAL) {
        Alarms.clearSnooze(context)
        Alarms.done(context, alarm)
    } else if (!Ring.active) {
        Ring.load(store, alarm)
        context.startActivity(RingActivity.intent(context, early = true))
    }
}
