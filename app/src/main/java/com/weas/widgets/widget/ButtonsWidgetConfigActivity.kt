package com.weas.widgets.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.weas.widgets.MainActivity
import com.weas.widgets.R
import com.weas.widgets.data.CustomButtonEntry
import com.weas.widgets.data.PrefsStore
import com.weas.widgets.data.SupabaseClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ButtonsWidgetConfigActivity : AppCompatActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var prefs: PrefsStore
    private lateinit var listContainer: LinearLayout
    private lateinit var emptyText: TextView
    private lateinit var btnSave: MaterialButton

    private val selectedIds = mutableListOf<String>()
    private var buttons: List<CustomButtonEntry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        setContentView(R.layout.activity_buttons_config)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        prefs = PrefsStore(this)
        listContainer = findViewById(R.id.config_buttons_list)
        emptyText = findViewById(R.id.config_empty_text)
        btnSave = findViewById(R.id.btn_save_widget_buttons)

        if (!prefs.isLoggedIn()) {
            emptyText.text = "Сначала войди в аккаунт в приложении WEAS Widgets, а потом добавь виджет."
            emptyText.visibility = View.VISIBLE
            btnSave.text = "Открыть WEAS Widgets"
            btnSave.setOnClickListener {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
            return
        }

        selectedIds.clear()
        selectedIds.addAll(prefs.getWidgetButtonIds(appWidgetId).take(2))

        buttons = prefs.getCustomButtons()
        renderButtonsList()

        // Also refresh buttons from Supabase in background
        CoroutineScope(Dispatchers.IO).launch {
            val fresh = SupabaseClient(this@ButtonsWidgetConfigActivity).fetchCustomButtonsOnly()
            withContext(Dispatchers.Main) {
                buttons = fresh
                val validIds = fresh.map { it.id }.toSet()
                selectedIds.retainAll { it in validIds }
                renderButtonsList()
            }
        }

        btnSave.setOnClickListener {
            if (selectedIds.isEmpty()) {
                Toast.makeText(this, "Выбери хотя бы 1 кнопку", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.saveWidgetButtonIds(appWidgetId, selectedIds.take(2))
            val manager = AppWidgetManager.getInstance(this)
            ButtonsWidgetProvider.updateWidget(this, manager, appWidgetId)

            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(Activity.RESULT_OK, resultValue)
            finish()
        }
    }

    private fun renderButtonsList() {
        listContainer.removeAllViews()
        if (buttons.isEmpty()) {
            emptyText.text = "Кнопок пока нет. Создай их в приложении WEAS (Дополнительно → Кнопки), затем нажми «Обновить»."
            emptyText.visibility = View.VISIBLE
            btnSave.isEnabled = false
            return
        }

        emptyText.visibility = View.GONE
        btnSave.isEnabled = true
        btnSave.text = if (selectedIds.isEmpty()) {
            "Сохранить виджет"
        } else {
            "Сохранить виджет (выбрано: ${selectedIds.size}/2)"
        }

        val dp = { v: Int ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                v.toFloat(),
                resources.displayMetrics
            ).toInt()
        }

        for (entry in buttons) {
            val isSelected = selectedIds.contains(entry.id)
            val (bgRes, textColorRes) = ButtonsWidgetProvider.pastelStyle(entry.color)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(bgRes)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                alpha = if (isSelected) 1.0f else 0.72f
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = dp(10)
                layoutParams = lp
            }

            val emojiView = TextView(this).apply {
                text = entry.emoji.ifBlank { "✨" }
                textSize = 20f
            }

            val labelView = TextView(this).apply {
                text = entry.label
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@ButtonsWidgetConfigActivity, textColorRes))
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                lp.marginStart = dp(12)
                layoutParams = lp
            }

            val checkView = TextView(this).apply {
                text = if (isSelected) "✓" else "+"
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@ButtonsWidgetConfigActivity, textColorRes))
            }

            row.addView(emojiView)
            row.addView(labelView)
            row.addView(checkView)

            row.setOnClickListener {
                if (selectedIds.contains(entry.id)) {
                    selectedIds.remove(entry.id)
                } else {
                    if (selectedIds.size >= 2) {
                        Toast.makeText(
                            this,
                            "Можно выбрать максимум 2 кнопки для одного виджета",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    selectedIds.add(entry.id)
                }
                renderButtonsList()
            }

            listContainer.addView(row)
        }
    }
}
