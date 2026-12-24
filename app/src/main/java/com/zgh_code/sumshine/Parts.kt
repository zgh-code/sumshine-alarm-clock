/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A row of choices with a block that slides to the picked one. */
@Composable
fun Choices(labels: List<String>, picked: Int, height: Dp = 48.dp, size: Int = 16, onPick: (Int) -> Unit) {
    val slot by animateFloatAsState(
        picked.coerceAtLeast(0).toFloat(), tween(520, easing = FastOutSlowInEasing), label = "slide",
    )
    val shade by animateFloatAsState(if (picked < 0) 0f else 1f, tween(400), label = "shade")
    Row(
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(8.dp)).background(C.track).drawBehind {
            val gap = 4.dp.toPx()
            val w = (this.size.width - gap * 2) / labels.size
            drawRoundRect(
                C.ink, Offset(gap + slot * w, gap), Size(w, this.size.height - gap * 2),
                CornerRadius(5.dp.toPx()), alpha = shade,
            )
        }.padding(horizontal = 4.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val ink by animateColorAsState(if (i == picked) C.bg else C.ink, tween(420), label = "ink")
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .selectable(i == picked, role = Role.RadioButton, onClick = { onPick(i) }),
                contentAlignment = Alignment.Center,
            ) { Words(label, size = size, weight = FontWeight.SemiBold, color = ink, maxLines = 1) }
        }
    }
}

/** Content that slides open and closed. */
@Composable
fun Reveal(open: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = open,
        enter = expandVertically(tween(520, easing = FastOutSlowInEasing)) + fadeIn(tween(520)),
        exit = shrinkVertically(tween(420, easing = FastOutSlowInEasing)) + fadeOut(tween(300)),
    ) { content() }
}

/** Rows that share one rounded panel. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(Soft).background(C.panel)) { content() }
}

/** A thin line between the rows of a [Panel]. */
@Composable
fun Line() = Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(C.line))

/** A setting that shows its value and opens to change it. */
@Composable
fun OptionRow(label: String, value: String, open: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Words(label, size = 18)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Words(value, size = 18, color = if (open) C.accent else C.muted, maxLines = 1)
            }
        }
        Reveal(open) {
            Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) { content() }
        }
    }
}

/** A message that needs attention, with one button. */
@Composable
fun NoteCard(text: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Soft).background(C.panel)
            .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Words(text, Modifier.weight(1f), size = 16)
        TextButton(action, Modifier.width(100.dp).height(48.dp), fill = C.track, size = 16, onClick = onClick)
    }
}

/** The pages in the bar along the bottom. */
enum class Tab(val label: String) { ALARMS("Alarms"), BEDTIME("Bedtime"), SETTINGS("Settings") }

/** The room to leave under anything that scrolls behind the [TabBar]. */
val BAR_SPACE = 84.dp

/** The bar along the bottom. */
@Composable
fun TabBar(picked: Tab, onPick: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(66.dp).padding(horizontal = 12.dp)) {
            Tab.entries.forEach { tab -> TabButton(tab, tab == picked) { onPick(tab) } }
        }
    }
}

@Composable
private fun RowScope.TabButton(tab: Tab, picked: Boolean, onClick: () -> Unit) {
    val ink by animateColorAsState(if (picked) C.accent else C.muted, tween(450), label = "tab")
    Column(
        Modifier.weight(1f).fillMaxHeight().selectable(picked, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            when (tab) {
                Tab.ALARMS -> bell(ink)
                Tab.BEDTIME -> moon(ink)
                Tab.SETTINGS -> sliders(ink)
            }
        }
        Words(tab.label, size = 14, weight = FontWeight.SemiBold, color = ink, maxLines = 1)
    }
}

private fun DrawScope.stroke(color: Color, x1: Float, y1: Float, x2: Float, y2: Float) {
    val u = size.width / 24f
    drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 2f * u, StrokeCap.Round)
}

private fun DrawScope.ring(color: Color, x: Float, y: Float, r: Float) {
    val u = size.width / 24f
    drawCircle(color, r * u, Offset(x * u, y * u), style = Stroke(2f * u))
}

private fun DrawScope.bell(color: Color) {
    val u = size.width / 24f
    drawArc(
        color, 180f, 180f, false, Offset(6.6f * u, 4.6f * u), Size(10.8f * u, 10.8f * u), style = Stroke(2f * u),
    )
    stroke(color, 6.6f, 10f, 6.6f, 14.6f)
    stroke(color, 17.4f, 10f, 17.4f, 14.6f)
    stroke(color, 6.6f, 14.6f, 5f, 17f)
    stroke(color, 17.4f, 14.6f, 19f, 17f)
    stroke(color, 5f, 17f, 19f, 17f)
    stroke(color, 10.5f, 20.4f, 13.5f, 20.4f)
}

private val moons = HashMap<Float, Path>()

/** Returns a crescent, kept for each size because cutting shapes is slow. */
private fun crescent(u: Float): Path = moons.getOrPut(u) {
    val whole = Path().apply { addOval(Rect(Offset(3.5f * u, 4f * u), Size(16f * u, 16f * u))) }
    val bite = Path().apply { addOval(Rect(Offset(9.5f * u, 1.8f * u), Size(13f * u, 13f * u))) }
    Path.combine(PathOperation.Difference, whole, bite)
}

/** Draws the moon used for bedtime. */
fun DrawScope.moon(color: Color) {
    val u = size.width / 24f
    drawPath(crescent(u), color, style = Stroke(2f * u, join = StrokeJoin.Round))
}

/** Draws the half sun used for waking up. */
fun DrawScope.sunup(color: Color) {
    val u = size.width / 24f
    drawArc(
        color, 180f, 180f, false, Offset(6.5f * u, 10f * u), Size(11f * u, 11f * u), style = Stroke(2.2f * u),
    )
    drawLine(color, Offset(2.5f * u, 15.5f * u), Offset(7.6f * u, 15.5f * u), 2.2f * u)
    drawLine(color, Offset(16.4f * u, 15.5f * u), Offset(21.5f * u, 15.5f * u), 2.2f * u)
}

private fun DrawScope.sliders(color: Color) {
    stroke(color, 4f, 8f, 13f, 8f)
    stroke(color, 19f, 8f, 20f, 8f)
    stroke(color, 4f, 16f, 5f, 16f)
    stroke(color, 11f, 16f, 20f, 16f)
    ring(color, 16f, 8f, 2.6f)
    ring(color, 8f, 16f, 2.6f)
}

/** A titled list of actions, shown by [MenuLayer]. */
class Menu(val title: String, val note: String, val actions: List<Pair<String, () -> Unit>>)

/** The menu that opens when a card is held, over a dimmed page. */
@Composable
fun MenuLayer(open: Boolean, menu: Menu?, side: Alignment, width: Dp, onClose: () -> Unit) {
    AnimatedVisibility(visible = open, enter = fadeIn(tween(350)), exit = fadeOut(tween(300))) {
        Box(
            Modifier.fillMaxSize().background(C.bg.copy(alpha = 0.82f))
                .pointerInput(Unit) { detectTapGestures { onClose() } }
                .semantics {
                    contentDescription = "Close menu"
                    onClick("Close") {
                        onClose()
                        true
                    }
                }
        )
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = side) {
        Box(Modifier.width(width).padding(12.dp), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(
                visible = open,
                enter = fadeIn(tween(350)) + scaleIn(tween(450, easing = FastOutSlowInEasing), 0.9f),
                exit = fadeOut(tween(250)) + scaleOut(tween(300, easing = FastOutSlowInEasing), 0.94f),
            ) {
                if (menu != null) {
                    Column(
                        Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(Soft).background(C.panel)
                            .pointerInput(Unit) { detectTapGestures { } }
                            .padding(vertical = 14.dp)
                    ) {
                        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                            Words(menu.title, size = 26, weight = FontWeight.Bold, maxLines = 1)
                            if (menu.note.isNotEmpty()) Words(menu.note, size = 16, color = C.muted)
                        }
                        menu.actions.forEach { (label, run) ->
                            Line()
                            Box(
                                Modifier.fillMaxWidth().heightIn(min = 58.dp)
                                    .clickable(role = Role.Button) {
                                        onClose()
                                        run()
                                    }
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) { Words(label, size = 19, weight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
    }
}

/** A short message with an optional action, shown by [MessageBar]. */
class Message(val text: String, val action: String = "", val run: () -> Unit = {})

/** A strip along the bottom that shows a [Message]. */
@Composable
fun MessageBar(open: Boolean, message: Message?, onDone: () -> Unit) {
    AnimatedVisibility(visible = open, enter = fadeIn(tween(400)), exit = fadeOut(tween(500))) {
        if (message != null) {
            Row(
                Modifier.padding(horizontal = 20.dp).widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 56.dp)
                    .clip(Soft).background(C.ink).padding(start = 22.dp, end = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Words(message.text, Modifier.weight(1f), weight = FontWeight.SemiBold, color = C.bg)
                if (message.action.isNotEmpty()) {
                    TextButton(message.action, Modifier.width(92.dp).height(48.dp), fill = C.ink, ink = C.bg, edge = C.muted, shape = Small) {
                        message.run()
                        onDone()
                    }
                }
            }
        }
    }
}
