package com.weas.widgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.weas.widgets.R
import com.weas.widgets.data.CustomButtonEntry
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.sync.SyncScheduler

class ButtonsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
        if (PrefsStore(context).isLoggedIn()) {
            SyncScheduler.schedulePeriodic(context)
            SyncScheduler.triggerNow(context)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = PrefsStore(context)
        appWidgetIds.forEach { prefs.removeWidgetButtonIds(it) }
    }

    companion object {
        fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            feedbackSlot: Int = -1,
            feedbackText: String = ""
        ) {
            val prefs = PrefsStore(context)
            val views = RemoteViews(context.packageName, R.layout.widget_buttons)

            if (!prefs.isLoggedIn()) {
                views.setViewVisibility(R.id.buttons_empty_box, View.VISIBLE)
                views.setViewVisibility(R.id.quick_btn_1, View.GONE)
                views.setViewVisibility(R.id.quick_btn_2, View.GONE)
                views.setTextViewText(R.id.buttons_empty_label, "Войди в\nWEAS Widgets")
                views.setOnClickPendingIntent(
                    R.id.buttons_empty_box,
                    WidgetUpdater.openAppPendingIntent(context, 5000 + appWidgetId)
                )
                manager.updateAppWidget(appWidgetId, views)
                return
            }

            val allButtons = prefs.getCustomButtons().associateBy { it.id }
            val selectedIds = prefs.getWidgetButtonIds(appWidgetId)
            val selected = selectedIds.mapNotNull { allButtons[it] }.take(2)

            if (selected.isEmpty()) {
                views.setViewVisibility(R.id.buttons_empty_box, View.VISIBLE)
                views.setViewVisibility(R.id.quick_btn_1, View.GONE)
                views.setViewVisibility(R.id.quick_btn_2, View.GONE)
                views.setTextViewText(R.id.buttons_empty_label, "Нажми, чтобы\nвыбрать кнопки")
                views.setOnClickPendingIntent(
                    R.id.buttons_empty_box,
                    WidgetUpdater.openButtonsConfigPendingIntent(context, appWidgetId)
                )
                manager.updateAppWidget(appWidgetId, views)
                return
            }

            views.setViewVisibility(R.id.buttons_empty_box, View.GONE)

            // Slot 1
            views.setViewVisibility(R.id.quick_btn_1, View.VISIBLE)
            bindButtonSlot(
                context = context,
                views = views,
                appWidgetId = appWidgetId,
                slotIndex = 0,
                containerId = R.id.quick_btn_1,
                emojiId = R.id.quick_btn_1_emoji,
                labelId = R.id.quick_btn_1_label,
                entry = selected[0],
                feedback = if (feedbackSlot == 0) feedbackText else ""
            )

            // Slot 2 (only if 2 buttons chosen)
            if (selected.size >= 2) {
                views.setViewVisibility(R.id.quick_btn_2, View.VISIBLE)
                bindButtonSlot(
                    context = context,
                    views = views,
                    appWidgetId = appWidgetId,
                    slotIndex = 1,
                    containerId = R.id.quick_btn_2,
                    emojiId = R.id.quick_btn_2_emoji,
                    labelId = R.id.quick_btn_2_label,
                    entry = selected[1],
                    feedback = if (feedbackSlot == 1) feedbackText else ""
                )
            } else {
                views.setViewVisibility(R.id.quick_btn_2, View.GONE)
            }

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun bindButtonSlot(
            context: Context,
            views: RemoteViews,
            appWidgetId: Int,
            slotIndex: Int,
            containerId: Int,
            emojiId: Int,
            labelId: Int,
            entry: CustomButtonEntry,
            feedback: String
        ) {
            val (bgRes, textColorRes) = pastelStyle(entry.color)
            views.setInt(containerId, "setBackgroundResource", bgRes)
            views.setTextColor(labelId, ContextCompat.getColor(context, textColorRes))

            if (feedback.isNotBlank()) {
                views.setTextViewText(emojiId, "✓")
                views.setTextViewText(labelId, feedback)
            } else {
                views.setTextViewText(emojiId, entry.emoji.ifBlank { "✨" })
                views.setTextViewText(labelId, entry.label)
            }

            views.setOnClickPendingIntent(
                containerId,
                WidgetUpdater.pressButtonPendingIntent(context, appWidgetId, slotIndex, entry.id)
            )
        }

        fun pastelStyle(colorKey: String): Pair<Int, Int> {
            return when (colorKey.lowercase()) {
                "blue" -> Pair(R.drawable.bg_btn_blue, R.color.btn_blue_text)
                "green" -> Pair(R.drawable.bg_btn_green, R.color.btn_green_text)
                "yellow" -> Pair(R.drawable.bg_btn_yellow, R.color.btn_yellow_text)
                else -> Pair(R.drawable.bg_btn_rose, R.color.btn_rose_text)
            }
        }
    }
}
