/*
 * Copyright (C) 2026 zgh-code
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.zgh_code.sumshine

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserManager
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import kotlin.math.ceil

/** The home screen widget that shows the next alarm. */
class NextAlarmWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    companion object {
        /**
         * Redraws every copy of the widget.
         *
         * Alarms call this too, so nothing that goes wrong here may stop one from ringing. Widgets
         * can't be reached at all before the first unlock.
         */
        fun refresh(context: Context) {
            try {
                if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
                val manager = AppWidgetManager.getInstance(context) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(context, NextAlarmWidget::class.java))
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, draw(context))
            } catch (e: RuntimeException) {
                Log.w("Sumshine", "Could not update the widget", e)
            }
        }

        private fun draw(context: Context): RemoteViews {
            val store = Store.get(context)
            val look = themeAt(store.theme, store.gradient)
            val next = nextUp(store.alarms, store.snoozeAt, store.napAt, System.currentTimeMillis())
            val time = next?.at?.toTime()
            val minute = if (time == null) 0 else time.hour * 60 + time.minute
            val big = if (time == null) "None" else clockText(minute)
            val half = if (time == null) "" else halfText(minute)
            val line = next?.line ?: "Next alarm"
            val views = RemoteViews(context.packageName, R.layout.widget_next)
            views.setInt(R.id.widget_back, "setColorFilter", look.bg.toArgb())
            views.setImageViewBitmap(R.id.widget_line, small(context, line, look.muted.toArgb()))
            views.setImageViewBitmap(R.id.widget_time, large(context, big, half, look.accent.toArgb()))
            views.setContentDescription(android.R.id.background, "Next alarm: $big $half, $line")
            views.setOnClickPendingIntent(
                android.R.id.background,
                PendingIntent.getActivity(
                    context, 102, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return views
        }

        // A widget can't use the app's font, so the words are drawn as pictures.
        private fun pen(context: Context, font: Int, size: Float, ink: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = context.resources.getFont(font)
            textSize = size
            color = ink
        }

        private fun small(context: Context, text: String, ink: Int): Bitmap {
            val pen = pen(context, R.font.barlow_semibold, 56f, ink)
            val short = TextUtils.ellipsize(text, pen, 620f, TextUtils.TruncateAt.END).toString()
            val metrics = pen.fontMetrics
            val picture = Bitmap.createBitmap(
                ceil(pen.measureText(short)).toInt().coerceAtLeast(1), ceil(metrics.descent - metrics.ascent).toInt(),
                Bitmap.Config.ARGB_8888,
            )
            Canvas(picture).drawText(short, 0f, -metrics.ascent, pen)
            return picture
        }

        private fun large(context: Context, text: String, half: String, ink: Int): Bitmap {
            val pen = pen(context, R.font.barlow_bold, 190f, ink)
            val halfPen = pen(context, R.font.barlow_semibold, 78f, ink)
            val width = pen.measureText(text)
            val gap = if (half.isEmpty()) 0f else 18f
            val height = 140
            val picture = Bitmap.createBitmap(
                ceil(width + gap + halfPen.measureText(half)).toInt(), height, Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(picture)
            canvas.drawText(text, 0f, height - 3f, pen)
            canvas.drawText(half, width + gap, height - 3f, halfPen)
            return picture
        }
    }
}
