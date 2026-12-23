package com.weas.widgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.weas.widgets.R
import com.weas.widgets.data.MoodEntry
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.sync.SyncScheduler
import com.weas.widgets.util.Formatters

class MoodWidgetProvider : AppWidgetProvider() {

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
            val views = RemoteViews(context.packageName, R.layout.widget_mood)

            if (!prefs.isLoggedIn()) {
                views.setTextViewText(R.id.mood_partner_emoji, "🔒")
                views.setTextViewText(R.id.mood_partner_header, "Партнёр")
                views.setTextViewText(R.id.mood_partner_label, "Войди в приложение")
                views.setInt(R.id.mood_partner_box, "setBackgroundResource", R.drawable.bg_mood_gray)

                views.setTextViewText(R.id.mood_me_emoji, "✨")
                views.setTextViewText(R.id.mood_me_header, "Я")
                views.setTextViewText(R.id.mood_me_label, "Нет данных")
                views.setInt(R.id.mood_me_box, "setBackgroundResource", R.drawable.bg_mood_gray)
            } else {
                bindMoodRow(
                    views = views,
                    boxId = R.id.mood_partner_box,
                    emojiId = R.id.mood_partner_emoji,
                    headerId = R.id.mood_partner_header,
                    labelId = R.id.mood_partner_label,
                    fallbackName = prefs.partnerName,
                    entry = prefs.getMood(isPartner = true),
                    defaultBg = R.drawable.bg_mood_coral
                )
                bindMoodRow(
                    views = views,
                    boxId = R.id.mood_me_box,
                    emojiId = R.id.mood_me_emoji,
                    headerId = R.id.mood_me_header,
                    labelId = R.id.mood_me_label,
                    fallbackName = prefs.myName,
                    entry = prefs.getMood(isPartner = false),
                    defaultBg = R.drawable.bg_mood_rose
                )
            }

            views.setOnClickPendingIntent(
                R.id.widget_mood_root,
                WidgetUpdater.openAppPendingIntent(context, 2000 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.mood_refresh_btn,
                WidgetUpdater.manualRefreshPendingIntent(context, 2500 + appWidgetId)
            )
            manager.updateAppWidget(appWidgetId, views)
        }

        private fun bindMoodRow(
            views: RemoteViews,
            boxId: Int,
            emojiId: Int,
            headerId: Int,
            labelId: Int,
            fallbackName: String,
            entry: MoodEntry?,
            defaultBg: Int
        ) {
            if (entry == null) {
                views.setTextViewText(emojiId, "✨")
                views.setTextViewText(headerId, fallbackName)
                views.setTextViewText(labelId, "Нет отметки")
                views.setInt(boxId, "setBackgroundResource", defaultBg)
            } else {
                views.setTextViewText(emojiId, entry.emoji.ifBlank { "✨" })
                val time = Formatters.formatCompactTime(entry.loggedAtIso)
                val header = if (time.isNotBlank()) "${entry.userName} · $time" else entry.userName
                views.setTextViewText(headerId, header)
                views.setTextViewText(labelId, entry.label.ifBlank { "Без названия" })
                views.setInt(boxId, "setBackgroundResource", moodBgForColorKey(entry.colorKey))
            }
        }

        private fun moodBgForColorKey(key: String): Int {
            return when (key.lowercase()) {
                "coral", "red", "pink" -> R.drawable.bg_mood_coral
                "rose", "blush", "magenta" -> R.drawable.bg_mood_rose
                "peach", "orange", "apricot" -> R.drawable.bg_mood_peach
                "yellow", "amber", "gold", "sun" -> R.drawable.bg_mood_yellow
                "green", "sage", "mint", "emerald" -> R.drawable.bg_mood_green
                "blue", "sky", "ocean", "cyan" -> R.drawable.bg_mood_blue
                "lavender", "purple", "violet", "lilac" -> R.drawable.bg_mood_lavender
                "gray", "grey", "slate", "neutral" -> R.drawable.bg_mood_gray
                else -> R.drawable.bg_mood_coral
            }
        }
    }
}
