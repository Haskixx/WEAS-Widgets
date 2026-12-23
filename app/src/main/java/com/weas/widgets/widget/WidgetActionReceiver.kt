package com.weas.widgets.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.data.SupabaseClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext

        when (action) {
            WidgetUpdater.ACTION_MANUAL_REFRESH -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val ok = SupabaseClient(appContext).syncAll()
                        WidgetUpdater.updateAllWidgets(appContext)
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                appContext,
                                if (ok) "Виджеты обновлены ♥" else "Не удалось обновить",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            WidgetUpdater.ACTION_PRESS_BUTTON -> {
                val buttonId = intent.getStringExtra(WidgetUpdater.EXTRA_BUTTON_ID).orEmpty()
                val widgetId = intent.getIntExtra(
                    WidgetUpdater.EXTRA_WIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                val slotIndex = intent.getIntExtra(WidgetUpdater.EXTRA_SLOT_INDEX, 0)
                if (buttonId.isBlank() || widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

                val prefs = PrefsStore(appContext)
                if (!prefs.isLoggedIn()) {
                    Toast.makeText(appContext, "Войди в WEAS Widgets", Toast.LENGTH_SHORT).show()
                    return
                }

                val pending = goAsync()
                val manager = AppWidgetManager.getInstance(appContext)
                ButtonsWidgetProvider.updateWidget(
                    context = appContext,
                    manager = manager,
                    appWidgetId = widgetId,
                    feedbackSlot = slotIndex,
                    feedbackText = "Отправляем..."
                )

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val ok = SupabaseClient(appContext).pressButton(buttonId)
                        ButtonsWidgetProvider.updateWidget(
                            context = appContext,
                            manager = manager,
                            appWidgetId = widgetId,
                            feedbackSlot = slotIndex,
                            feedbackText = if (ok) "✓ Отправлено!" else "Ошибка сети"
                        )
                        delay(1300L)
                        ButtonsWidgetProvider.updateWidget(
                            context = appContext,
                            manager = manager,
                            appWidgetId = widgetId
                        )
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
