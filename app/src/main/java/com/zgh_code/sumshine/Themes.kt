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

/** Returns a theme with one colour on black. */
private fun onBlack(name: String, accent: Color) = Palette(
    name, Color(0xFF000000), Color(0xFF1C1C1E), Color(0xFF38383A), Color(0xFF39393D),
    Color(0xFFFFFFFF), Color(0xFFA1A1A8), accent, Color(0xFF000000),
)

/**
 * Every theme, starting with the default. A new one may also need a style in [splashFor].
 *
 * The colours are close to each other in brightness, so that no theme stands out from the rest.
 */
val THEMES = listOf(
    onBlack("Orange", Color(0xFFEB933B)),
    onBlack("Red", Color(0xFFDC4844)),
    onBlack("Pink", Color(0xFFE37893)),
    onBlack("Green", Color(0xFF5BB878)),
    onBlack("Blue", Color(0xFF5793E6)),
    Palette(
        "Grey", Color(0xFF161719), Color(0xFF26282B), Color(0xFF404348), Color(0xFF484B51),
        Color(0xFFFFFFFF), Color(0xFFABAEB5), Color(0xFFC3C7CE), Color(0xFF101113), 0.16f,
    ),
)

/** The [THEMES] again for when the gradient is on, with a hint of each colour in everything. */
private val TINTED = listOf(
    Palette(
        "Orange", Color(0xFF0B0604), Color(0xFF261C13), Color(0xFF483A2E), Color(0xFF4C3C2F),
        Color(0xFFFFFFFF), Color(0xFFB2A59A), Color(0xFFEB933B), Color(0xFF0D0602),
    ),
    Palette(
        "Red", Color(0xFF0C0605), Color(0xFF281A19), Color(0xFF4B3835), Color(0xFF4F3A37),
        Color(0xFFFFFFFF), Color(0xFFB5A3A0), Color(0xFFDC4844), Color(0xFF0E0504),
    ),
    Palette(
        "Pink", Color(0xFF0B0607), Color(0xFF271A1D), Color(0xFF4A373B), Color(0xFF4E393D),
        Color(0xFFFFFFFF), Color(0xFFB5A2A6), Color(0xFFE37893), Color(0xFF0E0506),
    ),
    Palette(
        "Green", Color(0xFF050905), Color(0xFF162119), Color(0xFF324236), Color(0xFF344438),
        Color(0xFFFFFFFF), Color(0xFF9EACA1), Color(0xFF5BB878), Color(0xFF030904),
    ),
    Palette(
        "Blue", Color(0xFF05070C), Color(0xFF171F29), Color(0xFF343E4C), Color(0xFF364050),
        Color(0xFFFFFFFF), Color(0xFF9FA9B6), Color(0xFF5793E6), Color(0xFF04070F),
    ),
    THEMES.last(),
)

/** Returns the style for the screen shown while the app opens. */
fun splashFor(index: Int): Int = when (themeAt(index).name) {
    "Grey" -> R.style.Splash_Grey
    else -> R.style.Splash_Black
}

/** Returns a theme by its place in [THEMES], with tinted cards if the [gradient] is on. */
fun themeAt(index: Int, gradient: Boolean = false): Palette =
    (if (gradient) TINTED else THEMES)[index.coerceIn(0, THEMES.lastIndex)]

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
