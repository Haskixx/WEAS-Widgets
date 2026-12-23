package com.weas.widgets.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.data.SupabaseClient
import com.weas.widgets.widget.WidgetUpdater

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = PrefsStore(applicationContext)
        if (!prefs.isLoggedIn()) return Result.success()

        SupabaseClient(applicationContext).syncAll()
        WidgetUpdater.updateAllWidgets(applicationContext)
        return Result.success()
    }
}
