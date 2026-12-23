package com.weas.widgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.weas.widgets.R
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.sync.SyncScheduler
import com.weas.widgets.util.Formatters

class DaysWidgetProvider : AppWidgetProvider() {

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
            val views = RemoteViews(context.packageName, R.layout.widget_days)

            if (!prefs.isLoggedIn()) {
                views.setTextViewText(R.id.days_count_text, "WEAS")
                views.setTextViewText(R.id.days_subtitle_text, "Нажми, чтобы войти")
            } else {
                val days = Formatters.calculateDaysTogether(prefs.anniversaryDate)
                if (days != null) {
                    views.setTextViewText(R.id.days_count_text, "$days ${Formatters.pluralDays(days)}")
                    val since = Formatters.formatStartDateShort(prefs.anniversaryDate)
                    views.setTextViewText(
                        R.id.days_subtitle_text,
                        if (since.isNotBlank()) "вместе $since" else "вместе"
                    )
                } else {
                    views.setTextViewText(R.id.days_count_text, "— дней")
                    views.setTextViewText(R.id.days_subtitle_text, "укажи дату в WEAS")
                }
            }

            views.setOnClickPendingIntent(
                R.id.widget_days_root,
                WidgetUpdater.openAppPendingIntent(context, 1000 + appWidgetId)
            )
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
