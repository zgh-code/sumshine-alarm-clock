/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as SystemColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

/** The app's main window, holding the Alarms, Bedtime and Settings pages. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Not restored, so the app always starts on the alarms page.
        super.onCreate(null)
        if (!Ring.active) Alarms.restore(this, restarted = false)
        splashScreen.setSplashScreenTheme(splashFor(Store.get(this).theme))
        val dark = SystemBarStyle.dark(SystemColor.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        setContent { SumshineTheme(Store.get(this)) { App() } }
    }

    override fun onStart() {
        super.onStart()
        Ring.appVisible = true
        if (Ring.active) startActivity(RingActivity.intent(this))
    }

    override fun onStop() {
        Ring.appVisible = false
        super.onStop()
    }
}

private val NAPS = listOf(10, 20, 30, 45, 60, 90)

@Composable
private fun App() {
    val context = LocalContext.current
    val store = Store.get(context)
    var tab by rememberSaveable { mutableStateOf(Tab.ALARMS) }

    // The alarm being edited. On a narrow screen, `open` says whether its page is showing.
    var draft by remember { mutableStateOf<Alarm?>(null) }
    var open by remember { mutableStateOf(false) }

    var menu by remember { mutableStateOf<Menu?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Message?>(null) }
    var messageOpen by remember { mutableStateOf(false) }
    var messageCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(messageCount) {
        delay(5000)
        messageOpen = false
    }

    fun say(text: String, action: String = "", run: () -> Unit = {}) {
        message = Message(text, action, run)
        messageOpen = true
        messageCount += 1
    }

    // The draft if its alarm still exists, or else the first alarm.
    fun shown(): Alarm {
        val alarms = store.alarms
        draft?.let { mine -> if (mine.id == 0 || alarms.any { it.id == mine.id }) return mine }
        return others(alarms).firstOrNull() ?: Alarm()
    }

    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    // Asked when the first alarm is set, because that is when the reason is clear.
    fun askOnce() {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun sayRings(alarm: Alarm?) {
        if (alarm == null) return
        if (alarm.on) say(ringsText(ZonedDateTime.now(), alarm.ringAt.toTime())) else say("Android wouldn't set that alarm")
    }

    fun startEditing(alarm: Alarm) {
        draft = alarm
        open = true
    }

    fun save() {
        val saved = Alarms.save(context, shown())
        draft = saved
        open = false
        sayRings(saved)
        askOnce()
    }

    fun cancel() {
        val id = draft?.id ?: 0
        draft = if (id == 0) null else store.alarm(id)
        open = false
    }

    fun turn(alarm: Alarm, on: Boolean) {
        val changed = Alarms.turn(context, alarm.id, on)
        if (on) {
            sayRings(changed)
            askOnce()
        }
    }

    fun showMenu(title: String, note: String, actions: List<Pair<String, () -> Unit>>) {
        menu = Menu(title, note, actions)
        menuOpen = true
    }

    fun hold(alarm: Alarm) {
        val skipping = alarm.skipping(ZonedDateTime.now())
        val list = mutableListOf<Pair<String, () -> Unit>>()
        if (alarm.isBedtime) {
            list += "Open Bedtime" to { tab = Tab.BEDTIME }
        } else {
            list += "Edit" to { startEditing(alarm) }
            list += "Copy" to { startEditing(alarm.copy(id = 0, on = true, ringAt = 0L, skip = 0L)) }
        }
        if (alarm.on && alarm.days != 0) {
            list += (if (skipping) "Don't skip" else "Skip the next ring") to {
                sayRings(Alarms.skipNext(context, alarm.id, !skipping))
            }
        }
        list += (if (alarm.on) "Turn off" else "Turn on") to { turn(alarm, !alarm.on) }
        if (!alarm.isBedtime) {
            list += "Delete" to {
                val gone = Alarms.delete(context, alarm.id)
                if (gone != null) say("Alarm deleted", "Undo") { Alarms.putBack(context, gone) }
            }
        }
        showMenu(
            "${clockText(alarm.minute)} ${halfText(alarm.minute)}",
            listOf(if (alarm.isBedtime) "Bedtime alarm" else alarm.name, daysText(alarm.days)).filter { it.isNotBlank() }.joinToString(", "), list,
        )
    }

    fun remind(on: Boolean) {
        store.bedReminder = on
        Alarms.syncReminder(context)
        if (on) askOnce()
    }

    val actions = AlarmActions(
        add = { startEditing(Alarm()) },
        open = ::startEditing,
        openBedtime = { tab = Tab.BEDTIME },
        hold = ::hold,
        turn = ::turn,
        nap = {
            if (Alarms.setNap(context, store.napMinutes)) say("Up at ${timeText(store.napAt.toTime())}")
            askOnce()
        },
        cancelNap = { Alarms.clearNap(context) },
        holdNap = {
            showMenu("Nap", "How long?", NAPS.map { minutes -> "$minutes min" to { store.napMinutes = minutes } })
        },
        endSnooze = { endSnooze(context) },
        awake = { Alarms.endCheck(context) },
    )

    BoxWithConstraints(Modifier.fillMaxSize().page()) {
        val wide = maxWidth >= 640.dp
        val half = maxWidth / 2
        val alarm = shown()
        val stored = store.alarm(alarm.id)
        val changed = stored == null || !sameSettings(alarm, stored)

        // Folding the phone goes back to the list, unless an alarm was half changed.
        LaunchedEffect(wide) { if (!wide && !changed) open = false }

        val editor: @Composable (Alarm, Modifier) -> Unit = { which, modifier ->
            EditPane(
                store, which, live = ::shown,
                canSave = !wide || changed, canCancel = !wide || (changed && draft != null),
                edit = { change ->
                    draft = shown().change()
                    if (wide) open = true
                },
                onSave = ::save, onCancel = ::cancel, modifier = modifier,
            )
        }

        Crossfade(tab, animationSpec = tween(600), label = "tab") { which ->
            when (which) {
                Tab.BEDTIME -> BedtimeScreen(store, wide, ::turn, ::remind) { tab = Tab.ALARMS }
                Tab.SETTINGS -> SettingsScreen(store, ::remind, ::askOnce) { tab = Tab.ALARMS }
                Tab.ALARMS -> if (wide) {
                    Row(Modifier.fillMaxSize().safeDrawingPadding()) {
                        AlarmsPane(store, alarm.id.takeIf { it != 0 }, actions, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).fillMaxHeight().background(C.line))
                        editor(alarm, Modifier.weight(1f))
                    }
                } else {
                    Crossfade(open, animationSpec = tween(500), label = "edit") { editing ->
                        if (editing) {
                            // Keep showing what was there while the screen fades out.
                            var last by remember { mutableStateOf(alarm) }
                            SideEffect { if (open) last = alarm }
                            BackHandler(enabled = open) { cancel() }
                            editor(if (open) alarm else last, Modifier.safeDrawingPadding())
                        } else {
                            AlarmsPane(store, null, actions, Modifier.safeDrawingPadding())
                        }
                    }
                }
            }
        }

        val barWidth = if (wide && tab != Tab.SETTINGS) half else maxWidth
        val editingFolded = !wide && open && tab == Tab.ALARMS
        Column(Modifier.align(Alignment.BottomStart).width(barWidth), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(bottom = 12.dp)) {
                MessageBar(messageOpen && !editingFolded, message) { messageOpen = false }
            }
            AnimatedVisibility(!editingFolded, enter = fadeIn(tween(500)), exit = fadeOut(tween(250))) {
                TabBar(tab) { tab = it }
            }
        }

        MenuLayer(menuOpen, menu, Alignment.BottomStart, if (wide) half else maxWidth) { menuOpen = false }
        BackHandler(enabled = menuOpen) { menuOpen = false }
    }
}
