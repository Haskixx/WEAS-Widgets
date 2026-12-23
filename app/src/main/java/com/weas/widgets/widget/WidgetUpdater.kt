package com.weas.widgets.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.weas.widgets.MainActivity
import com.weas.widgets.data.PrefsStore

object WidgetUpdater {

    const val ACTION_MANUAL_REFRESH = "com.weas.widgets.ACTION_MANUAL_REFRESH"
    const val ACTION_PRESS_BUTTON = "com.weas.widgets.ACTION_PRESS_BUTTON"
    const val EXTRA_BUTTON_ID = "extra_button_id"
    const val EXTRA_WIDGET_ID = "extra_widget_id"
    const val EXTRA_SLOT_INDEX = "extra_slot_index"

    fun updateAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)

        val daysIds = manager.getAppWidgetIds(ComponentName(context, DaysWidgetProvider::class.java))
        daysIds.forEach { DaysWidgetProvider.updateWidget(context, manager, it) }

        val moodIds = manager.getAppWidgetIds(ComponentName(context, MoodWidgetProvider::class.java))
        moodIds.forEach { MoodWidgetProvider.updateWidget(context, manager, it) }

        val batteryIds = manager.getAppWidgetIds(ComponentName(context, BatteryWidgetProvider::class.java))
        batteryIds.forEach { BatteryWidgetProvider.updateWidget(context, manager, it) }

        val goalIds = manager.getAppWidgetIds(ComponentName(context, GoalWidgetProvider::class.java))
        goalIds.forEach { GoalWidgetProvider.updateWidget(context, manager, it) }

        val buttonIds = manager.getAppWidgetIds(ComponentName(context, ButtonsWidgetProvider::class.java))
        buttonIds.forEach { ButtonsWidgetProvider.updateWidget(context, manager, it) }
    }

    fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val prefs = PrefsStore(context)
        val intent = if (prefs.isLoggedIn()) {
            val url = prefs.webAppUrl.ifBlank { "https://weas-chi.vercel.app" }
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun manualRefreshPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java).apply {
            action = ACTION_MANUAL_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun pressButtonPendingIntent(
        context: Context,
        appWidgetId: Int,
        slotIndex: Int,
        buttonId: String
    ): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java).apply {
            action = ACTION_PRESS_BUTTON
            putExtra(EXTRA_WIDGET_ID, appWidgetId)
            putExtra(EXTRA_SLOT_INDEX, slotIndex)
            putExtra(EXTRA_BUTTON_ID, buttonId)
        }
        val requestCode = 50000 + appWidgetId * 10 + slotIndex
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun openButtonsConfigPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, ButtonsWidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(
            context,
            60000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
