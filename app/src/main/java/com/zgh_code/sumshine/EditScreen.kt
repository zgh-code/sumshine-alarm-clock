/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat

private val DAYS = listOf("M", "T", "W", "T", "F", "S", "S")
private val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/**
 * The page for setting up one alarm, which saves nothing until [onSave].
 *
 * Changes go through [edit] so that each one applies to the newest version of the alarm.
 */
@Composable
fun EditPane(
    store: Store,
    alarm: Alarm,
    live: () -> Alarm,
    canSave: Boolean,
    canCancel: Boolean,
    edit: (Alarm.() -> Alarm) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now by rememberNow()
    var open by rememberSaveable { mutableStateOf("") }
    fun toggle(name: String) { open = if (open == name) "" else name }

    Column(modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Words(
                alarm.name.ifBlank { if (alarm.id == 0) "New alarm" else "Alarm" },
                Modifier.weight(1f), size = 36, weight = FontWeight.Bold, maxLines = 1,
            )
            if (canCancel) {
                Box(
                    Modifier.height(48.dp).clip(Small).clickable(role = Role.Button, onClick = onCancel)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) { Words("Cancel", size = 18, weight = FontWeight.SemiBold, color = C.muted) }
            } else {
                Spacer(Modifier.height(48.dp))
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 12.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TimeWheel(
                    alarm.minute, live = { live().minute },
                    onChange = { minute -> edit { copy(minute = minute) } },
                )
                Words(
                    ringsText(now, nextRing(now, alarm.minute, alarm.days)),
                    Modifier.padding(top = 4.dp), weight = FontWeight.SemiBold, color = C.accent,
                )
            }

            Words(
                "To turn it off", Modifier.padding(top = 16.dp, bottom = 8.dp),
                size = 20, weight = FontWeight.SemiBold,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeCard("Normal", "Tap once", alarm.mode == OffMode.NORMAL, Modifier.weight(1f)) {
                    edit { copy(mode = OffMode.NORMAL) }
                }
                ModeCard("Tap math", "7 + 8", alarm.mode == OffMode.TAP, Modifier.weight(1f)) {
                    edit { copy(mode = OffMode.TAP) }
                }
                val typed = if (store.hardType) "14 × 3 + 6" else "27 + 15"
                ModeCard("Type math", typed, alarm.mode == OffMode.TYPE, Modifier.weight(1f)) {
                    edit { copy(mode = OffMode.TYPE) }
                }
            }

            Panel(Modifier.padding(top = 12.dp)) {
                OptionRow("Repeat", daysText(alarm.days), open == "days", { toggle("days") }) {
                    DayPicker(alarm.days) { bit -> edit { copy(days = days xor bit) } }
                }
                Line()
                OptionRow("Name", alarm.name.ifBlank { "None" }, open == "name", { toggle("name") }) {
                    NameBox(alarm.name) { text -> edit { copy(name = text) } }
                }
                Line()
                OptionRow("Sound", alarm.soundName, open == "sound", { toggle("sound") }) {
                    SoundPicker(alarm.soundUri) { uri, name -> edit { copy(soundUri = uri, soundName = name) } }
                }
                Line()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp)
                        .toggleable(alarm.snooze, role = Role.Switch) { on -> edit { copy(snooze = on) } }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Words("Snooze, ${store.snoozeMinutes} min", Modifier.weight(1f), size = 18)
                    FlipFace(alarm.snooze)
                }
            }
        }

        val fill by animateColorAsState(if (canSave) C.accent else C.panel, tween(450), label = "save")
        val ink by animateColorAsState(if (canSave) C.onAccent else C.muted, tween(450), label = "saveInk")
        TextButton(
            if (canSave) "Save" else "Saved", Modifier.fillMaxWidth().height(58.dp),
            fill = fill, ink = ink, size = 21, weight = FontWeight.Bold, enabled = canSave, onClick = onSave,
        )
    }
}

@Composable
private fun ModeCard(name: String, example: String, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val edge by animateColorAsState(if (picked) C.accent else C.panel, tween(450), label = "mode")
    Column(
        modifier.clip(Soft).background(edge).padding(3.dp)
            .clip(RoundedCornerShape(8.dp)).background(C.panel)
            .selectable(picked, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 78.dp).padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Words(name, weight = FontWeight.SemiBold, maxLines = 1)
        Words(example, size = 16, color = C.muted, maxLines = 1)
    }
}

/** The days of the week as one strip, with a button to pick them all. */
@Composable
fun DayPicker(days: Int, off: Color = C.track, onFlip: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(C.line), Arrangement.spacedBy(1.dp)) {
            DAYS.forEachIndexed { i, letter ->
                val on = days and (1 shl i) != 0
                val fill by animateColorAsState(if (on) C.ink else off, tween(420), label = "day")
                val ink by animateColorAsState(if (on) C.bg else C.ink, tween(420), label = "dayInk")
                Box(
                    Modifier.weight(1f).height(48.dp).background(fill)
                        .toggleable(on, role = Role.Checkbox) { onFlip(1 shl i) }
                        .semantics { contentDescription = DAY_NAMES[i] },
                    contentAlignment = Alignment.Center,
                ) { Words(letter, weight = FontWeight.SemiBold, color = ink) }
            }
        }
        val all = days == EVERY_DAY
        val fill by animateColorAsState(if (all) C.ink else off, tween(420), label = "all")
        val ink by animateColorAsState(if (all) C.bg else C.ink, tween(420), label = "allInk")
        // Flips the days that are left, or clears the week if every day is picked.
        TextButton(
            "Every day", Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp).semantics { selected = all },
            fill = fill, ink = ink, size = 17, weight = FontWeight.SemiBold, shape = RoundedCornerShape(8.dp),
        ) { onFlip(if (all) EVERY_DAY else days xor EVERY_DAY) }
        if (days == 0) {
            Words("No days picked, so it rings once.", Modifier.padding(start = 4.dp, top = 8.dp), size = 16, color = C.muted)
        }
    }
}

@Composable
private fun NameBox(name: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    BasicTextField(
        value = name,
        onValueChange = { onChange(it.replace("\n", " ").take(24)) },
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(C.track)
            .padding(horizontal = 16.dp, vertical = 13.dp).semantics { contentDescription = "Alarm name" },
        textStyle = TextStyle(color = C.ink, fontSize = 18.sp, fontWeight = FontWeight.Medium, fontFamily = Barlow),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        singleLine = true,
        cursorBrush = SolidColor(C.accent),
    )
}

/** A choice between the built-in chime and the sounds on the phone. */
@Composable
fun SoundPicker(uri: String, onPick: (String, String) -> Unit) {
    val context = LocalContext.current
    var note by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        val picked = if (result.resultCode == Activity.RESULT_OK && data != null) {
            IntentCompat.getParcelableExtra(data, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            null
        }
        if (picked != null) {
            val name = try {
                context.contentResolver.openAssetFileDescriptor(picked, "r")?.close()
                RingtoneManager.getRingtone(context, picked)?.getTitle(context) ?: "Phone sound"
            } catch (e: Exception) {
                null
            }
            if (name == null) {
                note = "The app can't open that sound, so nothing changed. Try another one."
            } else {
                note = ""
                onPick(picked.toString(), name)
            }
        }
    }
    Column {
        Choices(listOf("Chime", "Phone sounds"), if (uri.isEmpty()) 0 else 1) {
            note = ""
            if (it == 0) {
                onPick("", "Chime")
            } else {
                picker.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                )
            }
        }
        if (note.isNotEmpty()) Words(note, Modifier.padding(start = 4.dp, top = 8.dp), size = 16, color = C.muted)
    }
}
