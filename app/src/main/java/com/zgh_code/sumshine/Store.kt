/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Everything the app remembers, kept only on the phone.
 *
 * It uses storage that can be read before the first unlock, so alarms still ring if the phone
 * restarts overnight.
 */
class Store private constructor(private val prefs: SharedPreferences) {
    private var saved by mutableStateOf(decodeAlarms(prefs.getString("alarms", "") ?: ""))
    private var nextId by Pref(prefs, "nextId", 1)

    var alarms: List<Alarm>
        get() = saved
        set(value) {
            if (value == saved) return
            saved = value
            prefs.edit().putString("alarms", encodeAlarms(value)).apply()
        }

    /** Returns the alarm with this id, or null if there is none. */
    fun alarm(id: Int): Alarm? = alarms.firstOrNull { it.id == id }

    /** Adds an alarm, or replaces the one with the same id. */
    fun put(alarm: Alarm) {
        alarms = if (alarm(alarm.id) == null) alarms + alarm else alarms.map { if (it.id == alarm.id) alarm else it }
    }

    /** Returns an id that has not been used before. */
    fun newId(): Int = nextId.also { nextId = it + 1 }

    var napMinutes by Pref(prefs, "napMinutes", 20)
    var napAt by Pref(prefs, "napAt", 0L)
    private var napModeName by Pref(prefs, "napMode", OffMode.NORMAL.name)
    var napMode: OffMode
        get() = OffMode.entries.firstOrNull { it.name == napModeName } ?: OffMode.NORMAL
        set(value) { napModeName = value.name }

    /** When the snooze ends. It keeps its own copy of the alarm, so edits can't skip the math. */
    var snoozeAt by Pref(prefs, "snoozeAt", 0L)
    private var snoozedText by Pref(prefs, "snoozed", "")
    var snoozed: Alarm
        get() = decodeAlarms(snoozedText).firstOrNull() ?: Alarm()
        set(value) { snoozedText = encodeAlarms(listOf(value)) }
    var autoSnoozes by Pref(prefs, "autoSnoozes", 0)

    /** How long after an alarm to ask if you are still awake, or 0 to never ask. */
    var awakeMinutes by Pref(prefs, "awakeMinutes", 0)

    /** When that question comes up, or 0 if there isn't one waiting. */
    var askAt by Pref(prefs, "askAt", 0L)
    var asked by Pref(prefs, "asked", false)
    private var checkedText by Pref(prefs, "checked", "")
    var checked: Alarm
        get() = decodeAlarms(checkedText).firstOrNull() ?: Alarm()
        set(value) { checkedText = encodeAlarms(listOf(value)) }

    /** Whether to show a quiet notification 15 minutes before an alarm. */
    var soonNotice by Pref(prefs, "soonNotice", false)

    // Saved by name, so adding or moving a theme never changes the one that was picked.
    private var themeName by Pref(prefs, "themeName", THEMES[0].name)
    var theme: Int
        get() = THEMES.indexOfFirst { it.name == themeName }.coerceAtLeast(0)
        set(value) { themeName = themeAt(value).name }

    var tapProblems by Pref(prefs, "problems", 2)
    var typeProblems by Pref(prefs, "typeProblems", 1)
    var hardType by Pref(prefs, "hardType", false)
    var swapWrong by Pref(prefs, "swapWrong", false)
    var snoozeMinutes by Pref(prefs, "snoozeMinutes", 9)
    var buildSeconds by Pref(prefs, "buildSeconds", 30)
    var vibrate by Pref(prefs, "vibrate", true)

    private var bedMinute by Pref(prefs, "bedMinute", 22 * 60)
    val bedtime: Alarm get() = alarm(BEDTIME_ID) ?: Alarm(id = BEDTIME_ID, on = false)
    val sleep: Sleep get() = Sleep(bedMinute, bedtime.minute)

    /** Sets the time to be asleep by. */
    fun setBed(minute: Int) { bedMinute = minute }

    var bedReminder by Pref(prefs, "bedReminder", false)
    var gradient by Pref(prefs, "gradient", false)
    var napCard by Pref(prefs, "napCard", false)

    /** The old id of the alarm that became the bedtime alarm, until its schedule is cancelled. */
    var retiredId by Pref(prefs, "retiredId", 0)

    companion object {
        private var instance: Store? = null

        fun get(context: Context): Store = instance ?: run {
            val prefs = context.applicationContext.createDeviceProtectedStorageContext()
                .getSharedPreferences("sumshine", Context.MODE_PRIVATE)
            if (prefs.all.isEmpty()) firstTime(prefs)
            fromVersion1(prefs)
            fromVersion2(prefs)
            fromVersion4(prefs)
            fromVersion11(prefs)
            Store(prefs).also { instance = it }
        }

        /** Sets up a new install with bedtime from 10 PM to 7 AM, switched off. */
        private fun firstTime(prefs: SharedPreferences) {
            val bedtime = Alarm(id = BEDTIME_ID, minute = 7 * 60, name = "Wake up", on = false)
            prefs.edit()
                .putString("alarms", encodeAlarms(listOf(bedtime)))
                .putInt("bedMinute", 22 * 60)
                .commit()
        }

        /** Turns the single alarm of version 1 into the first one in the list. */
        private fun fromVersion1(prefs: SharedPreferences) {
            if (prefs.contains("alarms")) return
            val snooze = prefs.getInt("snoozeMinutes", 9)
            val mode = prefs.getString("mode", null)
            val first = Alarm(
                id = 1,
                minute = prefs.getInt("wakeMinute", 6 * 60 + 45),
                days = prefs.getInt("days", 0),
                mode = OffMode.entries.firstOrNull { it.name == mode } ?: OffMode.TYPE,
                on = prefs.getBoolean("armed", false),
                snooze = snooze > 0,
                soundUri = prefs.getString("soundUri", "") ?: "",
                soundName = prefs.getString("soundName", "Chime") ?: "Chime",
                ringAt = prefs.getLong("ringAt", 0L),
            )
            val edit = prefs.edit()
            edit.putString("alarms", encodeAlarms(listOf(first)))
            edit.putString("snoozed", encodeAlarms(listOf(first)))
            edit.putInt("nextId", 2)
            if (snooze == 0) edit.putInt("snoozeMinutes", 9)
            for (old in listOf("wakeMinute", "days", "mode", "armed", "ringAt", "soundUri", "soundName")) edit.remove(old)
            edit.commit()
        }

        /** Turns an alarm from version 2 into the bedtime alarm. */
        private fun fromVersion2(prefs: SharedPreferences) {
            val alarms = decodeAlarms(prefs.getString("alarms", "") ?: "")
            if (alarms.any { it.id == BEDTIME_ID }) return
            val old = bedtimeFrom(alarms, System.currentTimeMillis())
            val bedtime = (old ?: Alarm(minute = 6 * 60 + 45, days = 0b0011111, on = false))
                .copy(id = BEDTIME_ID, name = "Wake up")
            val edit = prefs.edit()
            edit.putString("alarms", encodeAlarms(alarms.filter { it.id != old?.id } + bedtime))
            edit.putInt("bedMinute", Math.floorMod(bedtime.minute - 8 * 60, DAY_MINUTES))
            if (old != null) edit.putInt("retiredId", old.id)
            for (gone in listOf("nightStart", "nightLevel", "nightStaysOn")) edit.remove(gone)
            edit.commit()
        }

        /** Converts the theme from a number, as saved up to version 4, to a name. */
        private fun fromVersion4(prefs: SharedPreferences) {
            if (!prefs.contains("theme")) return
            val names = listOf("Orange", "Orange", "Plum", "Pink", "Green", "Blue")
            prefs.edit()
                .putString("themeName", names.getOrElse(prefs.getInt("theme", 0)) { "Orange" })
                .remove("theme")
                .commit()
        }

        /** Moves anyone on a theme that is gone to the one that took its place. */
        private fun fromVersion11(prefs: SharedPreferences) {
            val name = when (prefs.getString("themeName", null)) {
                "Plum" -> "Red"
                "Purple" -> "Grey"
                else -> return
            }
            prefs.edit().putString("themeName", name).commit()
        }
    }
}

/** A saved value that Compose also observes. */
private class Pref<T : Any>(
    private val prefs: SharedPreferences,
    private val key: String,
    default: T,
) : ReadWriteProperty<Any?, T> {
    private val state = mutableStateOf(read(default))

    @Suppress("UNCHECKED_CAST")
    private fun read(default: T): T = when (default) {
        is Int -> prefs.getInt(key, default)
        is Long -> prefs.getLong(key, default)
        is Float -> prefs.getFloat(key, default)
        is Boolean -> prefs.getBoolean(key, default)
        else -> prefs.getString(key, default as String) ?: default
    } as T

    override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        if (value == state.value) return
        state.value = value
        val edit = prefs.edit()
        when (value) {
            is Int -> edit.putInt(key, value)
            is Long -> edit.putLong(key, value)
            is Float -> edit.putFloat(key, value)
            is Boolean -> edit.putBoolean(key, value)
            else -> edit.putString(key, value as String)
        }
        edit.apply()
    }
}
