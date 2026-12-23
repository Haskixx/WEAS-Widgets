package com.weas.widgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.BitmapFactory
import android.view.View
import android.widget.RemoteViews
import com.weas.widgets.R
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.data.SupabaseClient
import com.weas.widgets.sync.SyncScheduler
import com.weas.widgets.util.Formatters

class GoalWidgetProvider : AppWidgetProvider() {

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
            val views = RemoteViews(context.packageName, R.layout.widget_goal)

            if (!prefs.isLoggedIn()) {
                views.setTextViewText(R.id.goal_countdown, "WEAS")
                views.setTextViewText(R.id.goal_title, "Войди в приложение")
                views.setTextViewText(R.id.goal_date, "")
                views.setViewVisibility(R.id.goal_thumb, View.GONE)
            } else {
                val goal = prefs.getNearestGoal()
                if (goal == null) {
                    views.setTextViewText(R.id.goal_countdown, "Пусто")
                    views.setTextViewText(R.id.goal_title, "Добавь цель с датой в WEAS")
                    views.setTextViewText(R.id.goal_date, "")
                    views.setViewVisibility(R.id.goal_thumb, View.GONE)
                } else {
                    views.setTextViewText(R.id.goal_countdown, Formatters.formatGoalCountdown(goal.targetDate))
                    views.setTextViewText(R.id.goal_title, goal.title.ifBlank { "Цель" })
                    views.setTextViewText(R.id.goal_date, Formatters.formatGoalDate(goal.targetDate))

                    val thumbFile = SupabaseClient.goalThumbFile(context)
                    if (goal.photoUrl.isNotBlank() && thumbFile.exists()) {
                        val bmp = BitmapFactory.decodeFile(thumbFile.absolutePath)
                        if (bmp != null) {
                            views.setImageViewBitmap(R.id.goal_thumb, bmp)
                            views.setViewVisibility(R.id.goal_thumb, View.VISIBLE)
                        } else {
                            views.setViewVisibility(R.id.goal_thumb, View.GONE)
                        }
                    } else {
                        views.setViewVisibility(R.id.goal_thumb, View.GONE)
                    }
                }
            }

            views.setOnClickPendingIntent(
                R.id.widget_goal_root,
                WidgetUpdater.openAppPendingIntent(context, 4000 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.goal_refresh_btn,
                WidgetUpdater.manualRefreshPendingIntent(context, 4500 + appWidgetId)
            )
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
