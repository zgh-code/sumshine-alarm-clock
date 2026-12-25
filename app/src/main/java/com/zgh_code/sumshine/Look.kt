/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZonedDateTime
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** The font used everywhere in the app. */
val Barlow = FontFamily(
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

/** The corner for cards and buttons. */
val Soft: Shape = RoundedCornerShape(10.dp)

/** The corner for things inside cards and buttons. */
val Small: Shape = RoundedCornerShape(6.dp)

/** The background of a page, tinted at the top if the gradient is switched on. */
fun Modifier.page(): Modifier = drawWithCache {
    val fill = if (C.gradient == 0f) SolidColor(C.bg) else Brush.verticalGradient(0f to C.top, 0.6f to C.bg)
    onDrawBehind { drawRect(fill) }
}

/** Applies the chosen theme, and fades slowly to a new one when it changes. */
@Composable
fun SumshineTheme(store: Store, content: @Composable () -> Unit) {
    val target = themeAt(store.theme, store.gradient)
    remember {
        C.now = target
        C.gradient = if (store.gradient) 1f else 0f
        true
    }
    val activity = LocalActivity.current
    LaunchedEffect(target) {
        val from = C.now
        if (from != target) {
            animate(0f, 1f, animationSpec = tween(900, easing = FastOutSlowInEasing)) { t, _ ->
                C.now = mix(from, target, t)
            }
        }
        C.now = target
        activity?.window?.decorView?.setBackgroundColor(target.bg.toArgb())
    }
    LaunchedEffect(store.gradient) {
        val to = if (store.gradient) 1f else 0f
        if (C.gradient != to) animate(C.gradient, to, animationSpec = tween(900)) { value, _ -> C.gradient = value }
    }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = target.accent, onPrimary = target.onAccent, background = target.bg, onBackground = target.ink,
            surface = target.bg, onSurface = target.ink,
        ),
        content = content,
    )
}

/** Ordinary text, which grows with the phone's font size setting. */
@Composable
fun Words(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 17,
    weight: FontWeight = FontWeight.Medium,
    color: Color = C.ink,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text, modifier, color = color, fontSize = size.sp, fontWeight = weight, fontFamily = Barlow,
        textAlign = align, lineHeight = 1.35.em, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Large digits, sized to the space they sit in.
 *
 * They are measured from the top of the digits to the baseline, which removes the hidden gap that
 * fonts leave above and below.
 */
@Composable
fun Figures(
    text: String,
    size: Dp,
    modifier: Modifier = Modifier,
    color: Color = C.ink,
    weight: FontWeight = FontWeight.Bold,
) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(
        text,
        modifier.layout { measurable, limits ->
            val placed = measurable.measure(
                limits.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
            )
            val height = (size.toPx() * 0.71f).roundToInt()
            layout(placed.width, height) { placed.place(0, height - placed[FirstBaseline]) }
        },
        color = color,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(
            fontFamily = Barlow, fontWeight = weight, fontSize = fontSize,
            letterSpacing = (-0.03).em, fontFeatureSettings = "tnum",
        ),
    )
}

/** A pressable shape that shrinks a little under the finger and springs back slowly. */
@Composable
fun Press(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Color.Transparent,
    edge: Color? = null,
    shape: Shape = Soft,
    enabled: Boolean = true,
    clickLabel: String? = null,
    holdLabel: String? = null,
    onHold: (() -> Unit)? = null,
    align: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow),
        label = "press",
    )
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(fill)
            .then(if (edge != null) Modifier.border(2.dp, edge, shape) else Modifier)
            .combinedClickable(
                source, LocalIndication.current, enabled = enabled, onClickLabel = clickLabel, role = Role.Button,
                onLongClickLabel = holdLabel, onLongClick = onHold, onClick = onClick,
            ),
        contentAlignment = align,
    ) { content() }
}

/** A [Press] with a label. */
@Composable
fun TextButton(
    label: String,
    modifier: Modifier = Modifier,
    fill: Color = C.panel,
    edge: Color? = null,
    ink: Color = C.ink,
    size: Int = 18,
    weight: FontWeight = FontWeight.SemiBold,
    shape: Shape = Soft,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Press(onClick, modifier, fill, edge, shape, enabled) {
        Words(label, size = size, weight = weight, color = ink, maxLines = 1)
    }
}

/** An on and off switch. */
@Composable
fun Flip(on: Boolean, label: String, onAccent: Boolean = false, onChange: (Boolean) -> Unit) {
    Box(
        Modifier.size(64.dp, 48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.CenterEnd,
    ) { FlipFace(on, onAccent) }
}

/** The look of a [Flip], for rows that handle the tap themselves. */
@Composable
fun FlipFace(on: Boolean, onAccent: Boolean = false) {
    val bright = if (onAccent) C.onAccent else C.accent
    val dark = if (onAccent) C.accent else C.onAccent
    val slide by animateFloatAsState(if (on) 1f else 0f, tween(450, easing = FastOutSlowInEasing), label = "slide")
    val track by animateColorAsState(if (on) bright else C.track, tween(450), label = "track")
    val knob by animateColorAsState(if (on) dark else C.ink, tween(450), label = "knob")
    Canvas(Modifier.size(56.dp, 34.dp)) {
        drawRoundRect(track, cornerRadius = CornerRadius(12.dp.toPx()))
        val gap = 3.dp.toPx()
        val side = size.height - gap * 2
        drawRoundRect(
            knob, Offset(gap + slide * (size.width - size.height), gap), Size(side, side), CornerRadius(9.dp.toPx()),
        )
    }
}

/**
 * Returns the current time, updated every minute, or every second if [seconds] is set.
 *
 * It only updates while the app is on screen.
 */
@Composable
fun rememberNow(seconds: Boolean = false): State<ZonedDateTime> {
    val activity = LocalActivity.current as? ComponentActivity
    return produceState(ZonedDateTime.now(), activity, seconds) {
        val step = if (seconds) 1000L else 60_000L
        activity?.lifecycle?.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = ZonedDateTime.now()
                delay(step - System.currentTimeMillis() % step)
            }
        }
    }
}
