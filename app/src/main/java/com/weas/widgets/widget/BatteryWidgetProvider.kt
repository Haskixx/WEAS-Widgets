package com.weas.widgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import com.weas.widgets.R
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.sync.SyncScheduler
import com.weas.widgets.util.Formatters

class BatteryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
        if (PrefsStore(context).isLoggedIn()) {
            SyncScheduler.schedulePeriodic(context)
            SyncScheduler.triggerNow(context)
        }
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            val prefs = PrefsStore(context)
            val views = RemoteViews(context.packageName, R.layout.widget_battery)

            val battery = prefs.getPartnerBattery()
            views.setTextViewText(R.id.battery_partner_name, prefs.partnerName)

            val barLevel: Int
            if (!prefs.isLoggedIn()) {
                views.setTextViewText(R.id.battery_percent, "—")
                views.setTextViewText(R.id.battery_updated, "войти")
                barLevel = 0
            } else if (battery != null) {
                val bolt = if (battery.isCharging) "⚡" else ""
                views.setTextViewText(R.id.battery_percent, "$bolt${battery.level}%")
                val rel = Formatters.formatCompactTime(battery.updatedAtIso)
                views.setTextViewText(R.id.battery_updated, if (rel.isNotBlank()) rel else "ок")
                barLevel = battery.level
            } else {
                views.setTextViewText(R.id.battery_percent, "—%")
                views.setTextViewText(R.id.battery_updated, "нет данных")
                barLevel = 0
            }

            views.setImageViewBitmap(R.id.battery_bar_image, createBatteryBarBitmap(barLevel))

            views.setOnClickPendingIntent(
                R.id.widget_battery_root,
                WidgetUpdater.openAppPendingIntent(context, 3000 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.battery_refresh_btn,
                WidgetUpdater.manualRefreshPendingIntent(context, 3500 + appWidgetId)
            )

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun createBatteryBarBitmap(level: Int): Bitmap {
            val safe = level.coerceIn(0, 100)
            val width = 280
            val height = 36
            val radius = height / 2f

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            paint.color = Color.parseColor("#F3E7E9")
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)

            if (safe > 0) {
                val fillColor = when {
                    safe > 50 -> Color.parseColor("#6BA37A")
                    safe > 20 -> Color.parseColor("#E5A93C")
                    else -> Color.parseColor("#E07A7F")
                }
                paint.color = fillColor
                val fillWidth = maxOf(height.toFloat(), width * (safe / 100f))
                canvas.drawRoundRect(RectF(0f, 0f, fillWidth, height.toFloat()), radius, radius, paint)
            }

            return bitmap
        }
    }
}
