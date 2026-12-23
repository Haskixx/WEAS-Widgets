package com.weas.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.data.SupabaseClient
import com.weas.widgets.sync.SyncScheduler
import com.weas.widgets.util.Formatters
import com.weas.widgets.widget.BatteryWidgetProvider
import com.weas.widgets.widget.ButtonsWidgetProvider
import com.weas.widgets.widget.DaysWidgetProvider
import com.weas.widgets.widget.GoalWidgetProvider
import com.weas.widgets.widget.MoodWidgetProvider
import com.weas.widgets.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsStore

    private lateinit var loginContainer: LinearLayout
    private lateinit var dashboardContainer: LinearLayout
    private lateinit var inputUrl: TextInputEditText
    private lateinit var inputKey: TextInputEditText
    private lateinit var inputEmail: TextInputEditText
    private lateinit var inputPassword: TextInputEditText
    private lateinit var inputAppUrl: TextInputEditText
    private lateinit var errorText: TextView
    private lateinit var btnLogin: MaterialButton

    private lateinit var statusUserInfo: TextView
    private lateinit var statusSyncInfo: TextView
    private lateinit var btnSyncNow: MaterialButton
    private lateinit var btnOpenWeas: MaterialButton
    private lateinit var btnAddDays: MaterialButton
    private lateinit var btnAddMood: MaterialButton
    private lateinit var btnAddBattery: MaterialButton
    private lateinit var btnAddGoal: MaterialButton
    private lateinit var btnAddButtons: MaterialButton
    private lateinit var btnLogout: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PrefsStore(this)

        loginContainer = findViewById(R.id.login_container)
        dashboardContainer = findViewById(R.id.dashboard_container)
        inputUrl = findViewById(R.id.input_supabase_url)
        inputKey = findViewById(R.id.input_supabase_key)
        inputEmail = findViewById(R.id.input_email)
        inputPassword = findViewById(R.id.input_password)
        inputAppUrl = findViewById(R.id.input_app_url)
        errorText = findViewById(R.id.login_error_text)
        btnLogin = findViewById(R.id.btn_login)

        statusUserInfo = findViewById(R.id.status_user_info)
        statusSyncInfo = findViewById(R.id.status_sync_info)
        btnSyncNow = findViewById(R.id.btn_sync_now)
        btnOpenWeas = findViewById(R.id.btn_open_weas)
        btnAddDays = findViewById(R.id.btn_add_widget_days)
        btnAddMood = findViewById(R.id.btn_add_widget_mood)
        btnAddBattery = findViewById(R.id.btn_add_widget_battery)
        btnAddGoal = findViewById(R.id.btn_add_widget_goal)
        btnAddButtons = findViewById(R.id.btn_add_widget_buttons)
        btnLogout = findViewById(R.id.btn_logout)

        if (prefs.supabaseUrl.isNotBlank()) inputUrl.setText(prefs.supabaseUrl)
        if (prefs.supabaseAnonKey.isNotBlank()) inputKey.setText(prefs.supabaseAnonKey)
        if (prefs.email.isNotBlank()) inputEmail.setText(prefs.email)
        if (prefs.webAppUrl.isNotBlank()) inputAppUrl.setText(prefs.webAppUrl)

        btnLogin.setOnClickListener { performLogin() }
        btnSyncNow.setOnClickListener { runSyncNow() }
        btnOpenWeas.setOnClickListener {
            val url = prefs.webAppUrl.ifBlank { "https://weas-chi.vercel.app" }
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        btnAddDays.setOnClickListener { pinWidget(DaysWidgetProvider::class.java, "Дни вместе") }
        btnAddMood.setOnClickListener { pinWidget(MoodWidgetProvider::class.java, "Настроение") }
        btnAddBattery.setOnClickListener { pinWidget(BatteryWidgetProvider::class.java, "Заряд партнёра") }
        btnAddGoal.setOnClickListener { pinWidget(GoalWidgetProvider::class.java, "Ближайшая цель") }
        btnAddButtons.setOnClickListener { pinWidget(ButtonsWidgetProvider::class.java, "Быстрые кнопки") }

        btnLogout.setOnClickListener {
            SyncScheduler.cancelAll(this)
            prefs.clearAuth()
            WidgetUpdater.updateAllWidgets(this)
            renderState()
        }

        renderState()
        if (prefs.isLoggedIn()) {
            SyncScheduler.schedulePeriodic(this)
            runSyncNow(silent = true)
        }
    }

    private fun pinWidget(providerClass: Class<*>, title: String) {
        val mgr = AppWidgetManager.getInstance(this)
        if (!mgr.isRequestPinAppWidgetSupported) {
            Toast.makeText(
                this,
                "Твой экран не поддерживает добавление кнопкой — добавь «$title» через меню виджетов",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val provider = ComponentName(this, providerClass)
        val requested = mgr.requestPinAppWidget(provider, null, null)
        if (!requested) {
            Toast.makeText(
                this,
                "Не удалось открыть окно добавления — попробуй через зажатие рабочего стола",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun performLogin() {
        val url = inputUrl.text?.toString().orEmpty().trim()
        val key = inputKey.text?.toString().orEmpty().trim()
        val email = inputEmail.text?.toString().orEmpty().trim()
        val password = inputPassword.text?.toString().orEmpty()
        val appUrl = inputAppUrl.text?.toString().orEmpty().trim().ifBlank { "https://weas-chi.vercel.app" }

        if (!url.startsWith("http") || key.isBlank() || email.isBlank() || password.isBlank()) {
            errorText.text = "Заполни Supabase URL, Anon Key, Email и пароль."
            errorText.visibility = View.VISIBLE
            return
        }

        prefs.webAppUrl = appUrl
        errorText.visibility = View.GONE
        btnLogin.isEnabled = false
        btnLogin.text = "Подключаем..."

        CoroutineScope(Dispatchers.IO).launch {
            val client = SupabaseClient(this@MainActivity)
            val result = client.signIn(url, key, email, password)
            if (result.isSuccess) {
                client.syncAll()
                withContext(Dispatchers.Main) {
                    SyncScheduler.schedulePeriodic(this@MainActivity)
                    WidgetUpdater.updateAllWidgets(this@MainActivity)
                    btnLogin.isEnabled = true
                    btnLogin.text = "Войти и подключить виджеты"
                    inputPassword.setText("")
                    renderState()
                    Toast.makeText(this@MainActivity, "Готово! Можно добавлять виджеты ♥", Toast.LENGTH_SHORT).show()
                }
            } else {
                withContext(Dispatchers.Main) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "Войти и подключить виджеты"
                    errorText.text = result.exceptionOrNull()?.message ?: "Не удалось войти"
                    errorText.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun runSyncNow(silent: Boolean = false) {
        btnSyncNow.isEnabled = false
        btnSyncNow.text = "Обновляем..."
        CoroutineScope(Dispatchers.IO).launch {
            val ok = SupabaseClient(this@MainActivity).syncAll()
            withContext(Dispatchers.Main) {
                WidgetUpdater.updateAllWidgets(this@MainActivity)
                btnSyncNow.isEnabled = true
                btnSyncNow.text = "Обновить все виджеты сейчас"
                renderState()
                if (!silent) {
                    Toast.makeText(
                        this@MainActivity,
                        if (ok) "Виджеты обновлены ♥" else "Ошибка сети, проверь интернет",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun renderState() {
        if (prefs.isLoggedIn()) {
            loginContainer.visibility = View.GONE
            dashboardContainer.visibility = View.VISIBLE
            statusUserInfo.text = "Вы: ${prefs.myName} (${prefs.email})\nПартнёр: ${prefs.partnerName}"

            val lastSync = Formatters.formatRelativeTime(prefs.lastSyncIso).ifBlank { "ещё не было" }
            statusSyncInfo.text = "Последнее обновление: $lastSync"
        } else {
            loginContainer.visibility = View.VISIBLE
            dashboardContainer.visibility = View.GONE
        }
    }
}
