/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val PROBLEMS = listOf(1, 2, 3, 5)
private val SNOOZES = listOf(5, 9, 15, 20)
private val AWAKES = listOf(0, 3, 5, 10)
private val BUILDS = listOf(0, 15, 30, 60)

/** The Settings page. */
@Composable
fun SettingsScreen(store: Store, onReminder: (Boolean) -> Unit, askToNotify: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val checks by Troubles.watch(context)
    var open by rememberSaveable { mutableStateOf("") }
    fun toggle(name: String) { open = if (open == name) "" else name }
    BackHandler { onBack() }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 620.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = BAR_SPACE + 16.dp)
        ) {
            Words("Settings", size = 36, weight = FontWeight.Bold)

            Heading("Theme")
            THEMES.indices.chunked(3).forEach { three ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    three.forEach { i ->
                        Swatch(themeAt(i, store.gradient), i == store.theme, Modifier.weight(1f)) {
                            store.theme = i
                            NextAlarmWidget.refresh(context)
                            activity?.splashScreen?.setSplashScreenTheme(splashFor(i))
                        }
                    }
                }
            }

            Heading("Extras")
            Panel {
                SwitchRow("Nap card on the alarms page", store.napCard) { store.napCard = it }
                Line()
                SwitchRow("Gradient background", store.gradient) {
                    store.gradient = it
                    NextAlarmWidget.refresh(context)
                }
                Line()
                SwitchRow("Remind me at bedtime", store.bedReminder, onReminder)
            }

            Heading("Alarms")
            Panel {
                OptionRow("Snooze for", "${store.snoozeMinutes} min", open == "snooze", { toggle("snooze") }) {
                    Choices(SNOOZES.map { "$it min" }, SNOOZES.indexOf(store.snoozeMinutes)) {
                        store.snoozeMinutes = SNOOZES[it]
                    }
                }
                Line()
                OptionRow(
                    "Volume builds over", if (store.buildSeconds == 0) "Off" else "${store.buildSeconds} sec",
                    open == "build", { toggle("build") },
                ) {
                    Choices(BUILDS.map { if (it == 0) "Off" else "$it sec" }, BUILDS.indexOf(store.buildSeconds)) {
                        store.buildSeconds = BUILDS[it]
                    }
                }
                Line()
                OptionRow("Turn off a nap with", modeText(store.napMode), open == "nap", { toggle("nap") }) {
                    Choices(OffMode.entries.map { modeText(it) }, store.napMode.ordinal) {
                        store.napMode = OffMode.entries[it]
                    }
                }
                Line()
                SwitchRow("Vibrate with the alarm", store.vibrate) { store.vibrate = it }
                Line()
                SwitchRow("Notify me 15 minutes before", store.soonNotice) {
                    store.soonNotice = it
                    Alarms.syncSoon(context)
                    if (it) askToNotify()
                }
                Line()
                OptionRow(
                    "Ask if I'm still awake", if (store.awakeMinutes == 0) "Off" else "After ${store.awakeMinutes} min",
                    open == "awake", { toggle("awake") },
                ) {
                    Choices(AWAKES.map { if (it == 0) "Off" else "$it min" }, AWAKES.indexOf(store.awakeMinutes)) {
                        store.awakeMinutes = AWAKES[it]
                        if (AWAKES[it] == 0) Alarms.endCheck(context) else askToNotify()
                    }
                }
            }

            Heading("Tap math")
            Panel {
                OptionRow("Problems to solve", "${store.tapProblems}", open == "tap", { toggle("tap") }) {
                    Choices(PROBLEMS.map { "$it" }, PROBLEMS.indexOf(store.tapProblems)) {
                        store.tapProblems = PROBLEMS[it]
                    }
                }
                Line()
                SwitchRow("New problem after a mistake", store.swapWrong) { store.swapWrong = it }
            }

            Heading("Type math")
            Panel {
                OptionRow("Problems to solve", "${store.typeProblems}", open == "type", { toggle("type") }) {
                    Choices(PROBLEMS.map { "$it" }, PROBLEMS.indexOf(store.typeProblems)) {
                        store.typeProblems = PROBLEMS[it]
                    }
                }
                Line()
                SwitchRow("Harder problems", store.hardType) { store.hardType = it }
            }

            Heading("Will it ring?")
            Panel {
                checks.forEachIndexed { i, check ->
                    if (i > 0) Line()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 18.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Words(check.name, size = 18)
                            if (!check.ok) Words(check.why, size = 16, color = C.muted)
                        }
                        if (check.ok) {
                            Words("OK", color = C.muted, weight = FontWeight.SemiBold)
                        } else {
                            TextButton("Fix", Modifier.width(80.dp).height(48.dp), fill = C.accent, ink = C.onAccent) {
                                check.fix(context)
                            }
                        }
                    }
                }
            }

            var left by remember { mutableIntStateOf(0) }
            LaunchedEffect(left) {
                if (left > 0) {
                    delay(1000)
                    left -= 1
                }
            }
            Spacer(Modifier.height(14.dp))
            TextButton(
                if (left > 0) "Lock your phone now. Ringing in $left" else "Ring a test in 10 seconds",
                Modifier.fillMaxWidth().height(60.dp),
            ) { if (left == 0 && Alarms.ringTest(context, 10)) left = 10 }
            Words(
                "The test copies your next alarm, so you'll need to turn it off the same way.",
                Modifier.padding(top = 10.dp), size = 16, color = C.muted,
            )
        }
    }
}

@Composable
private fun Heading(text: String) =
    Words(text, Modifier.padding(top = 24.dp, bottom = 10.dp), size = 20, weight = FontWeight.SemiBold)

/** A button that previews a theme. */
@Composable
private fun Swatch(palette: Palette, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val edge by animateColorAsState(if (picked) C.ink else C.line, tween(450), label = "swatch")
    val shape = Soft
    Column(
        modifier.height(112.dp).clip(shape).background(palette.bg).border(if (picked) 4.dp else 2.dp, edge, shape)
            .selectable(picked, role = Role.RadioButton, onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth().height(36.dp).clip(Small).background(palette.panel)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) { Box(Modifier.width(32.dp).height(18.dp).clip(RoundedCornerShape(4.dp)).background(palette.accent)) }
        Words(palette.name, size = 16, weight = FontWeight.SemiBold, color = palette.ink, maxLines = 1)
    }
}

/** A setting that is either on or off. */
@Composable
fun SwitchRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).toggleable(on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Words(label, Modifier.weight(1f), size = 18)
        FlipFace(on)
    }
}
