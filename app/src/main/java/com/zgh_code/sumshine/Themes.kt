/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** The colours of a theme. The [tint] is how much of the accent shows at the top of the gradient. */
data class Palette(
    val name: String,
    val bg: Color,
    val panel: Color,
    val line: Color,
    val track: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val tint: Float = 0.34f,
)

/** Returns a theme with one bright colour on black. */
private fun onBlack(name: String, accent: Color, onAccent: Color = Color(0xFF000000)) = Palette(
    name, Color(0xFF000000), Color(0xFF1C1C1E), Color(0xFF38383A), Color(0xFF39393D),
    Color(0xFFFFFFFF), Color(0xFFA1A1A8), accent, onAccent,
)

/** Every theme, starting with the default. A new one may also need a style in [splashFor]. */
val THEMES = listOf(
    onBlack("Orange", Color(0xFFFF9F0A)),
    onBlack("Red", Color(0xFFC8141C), Color(0xFFFFFFFF)),
    onBlack("Pink", Color(0xFFFF6482)),
    onBlack("Green", Color(0xFF30DB5B)),
    onBlack("Blue", Color(0xFF2B6BFF), Color(0xFFFFFFFF)),
    Palette(
        "Grey", Color(0xFF232427), Color(0xFF323438), Color(0xFF4B4E54), Color(0xFF565960),
        Color(0xFFFFFFFF), Color(0xFFB9BCC3), Color(0xFFD5D8DE), Color(0xFF17181A), 0.16f,
    ),
)

/** Returns the style for the screen shown while the app opens. */
fun splashFor(index: Int): Int = when (themeAt(index).name) {
    "Grey" -> R.style.Splash_Grey
    else -> R.style.Splash_Black
}

/** Returns a theme by its place in [THEMES]. */
fun themeAt(index: Int): Palette = THEMES[index.coerceIn(0, THEMES.lastIndex)]

/** Blends two themes, from [a] at 0 to [b] at 1. */
fun mix(a: Palette, b: Palette, t: Float) = Palette(
    b.name, lerp(a.bg, b.bg, t), lerp(a.panel, b.panel, t), lerp(a.line, b.line, t), lerp(a.track, b.track, t),
    lerp(a.ink, b.ink, t), lerp(a.muted, b.muted, t), lerp(a.accent, b.accent, t), lerp(a.onAccent, b.onAccent, t),
    a.tint + (b.tint - a.tint) * t,
)

/** The colours on screen now, including part way through a fade between themes. */
object C {
    var now by mutableStateOf(THEMES[0])

    val bg get() = now.bg
    val panel get() = now.panel
    val line get() = now.line
    val track get() = now.track
    val ink get() = now.ink
    val muted get() = now.muted
    val accent get() = now.accent
    val onAccent get() = now.onAccent

    /** How far the gradient has faded in, from 0 to 1. */
    var gradient by mutableFloatStateOf(0f)

    /** The colour at the top of a page. */
    val top get() = lerp(bg, accent, now.tint * gradient)
}
