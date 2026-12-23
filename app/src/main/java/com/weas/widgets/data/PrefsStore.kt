package com.weas.widgets.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PrefsStore(context: Context) {

    private val prefs = context.getSharedPreferences("weas_widgets_prefs", Context.MODE_PRIVATE)

    var supabaseUrl: String
        get() = prefs.getString("supabase_url", "").orEmpty()
        set(value) = prefs.edit().putString("supabase_url", value.trim().trimEnd('/')).apply()

    var supabaseAnonKey: String
        get() = prefs.getString("supabase_anon_key", "").orEmpty()
        set(value) = prefs.edit().putString("supabase_anon_key", value.trim()).apply()

    var webAppUrl: String
        get() = prefs.getString("web_app_url", "https://weas-chi.vercel.app").orEmpty()
        set(value) = prefs.edit().putString("web_app_url", value.trim()).apply()

    var email: String
        get() = prefs.getString("email", "").orEmpty()
        set(value) = prefs.edit().putString("email", value.trim()).apply()

    var userId: String
        get() = prefs.getString("user_id", "").orEmpty()
        set(value) = prefs.edit().putString("user_id", value).apply()

    var accessToken: String
        get() = prefs.getString("access_token", "").orEmpty()
        set(value) = prefs.edit().putString("access_token", value).apply()

    var refreshToken: String
        get() = prefs.getString("refresh_token", "").orEmpty()
        set(value) = prefs.edit().putString("refresh_token", value).apply()

    var tokenExpiresAtSec: Long
        get() = prefs.getLong("token_expires_at", 0L)
        set(value) = prefs.edit().putLong("token_expires_at", value).apply()

    var myName: String
        get() = prefs.getString("my_name", "Я").orEmpty().ifBlank { "Я" }
        set(value) = prefs.edit().putString("my_name", value.ifBlank { "Я" }).apply()

    var partnerName: String
        get() = prefs.getString("partner_name", "Партнёр").orEmpty().ifBlank { "Партнёр" }
        set(value) = prefs.edit().putString("partner_name", value.ifBlank { "Партнёр" }).apply()

    var anniversaryDate: String
        get() = prefs.getString("anniversary_date", "").orEmpty()
        set(value) = prefs.edit().putString("anniversary_date", value).apply()

    var lastSyncIso: String
        get() = prefs.getString("last_sync_iso", "").orEmpty()
        set(value) = prefs.edit().putString("last_sync_iso", value).apply()

    fun isLoggedIn(): Boolean {
        return supabaseUrl.isNotBlank() &&
            supabaseAnonKey.isNotBlank() &&
            userId.isNotBlank() &&
            refreshToken.isNotBlank()
    }

    fun clearAuth() {
        prefs.edit()
            .remove("user_id")
            .remove("access_token")
            .remove("refresh_token")
            .remove("token_expires_at")
            .remove("my_name")
            .remove("partner_name")
            .remove("anniversary_date")
            .remove("last_sync_iso")
            .remove("mood_me")
            .remove("mood_partner")
            .remove("partner_battery")
            .remove("nearest_goal")
            .remove("custom_buttons")
            .apply()
    }

    fun saveMood(isPartner: Boolean, entry: MoodEntry?) {
        val key = if (isPartner) "mood_partner" else "mood_me"
        if (entry == null) {
            prefs.edit().remove(key).apply()
            return
        }
        val o = JSONObject().apply {
            put("userName", entry.userName)
            put("emoji", entry.emoji)
            put("label", entry.label)
            put("colorKey", entry.colorKey)
            put("loggedAtIso", entry.loggedAtIso)
        }
        prefs.edit().putString(key, o.toString()).apply()
    }

    fun getMood(isPartner: Boolean): MoodEntry? {
        val key = if (isPartner) "mood_partner" else "mood_me"
        val raw = prefs.getString(key, null) ?: return null
        return try {
            val o = JSONObject(raw)
            MoodEntry(
                userName = o.optString("userName", if (isPartner) partnerName else myName),
                emoji = o.optString("emoji", "✨").ifBlank { "✨" },
                label = o.optString("label", ""),
                colorKey = o.optString("colorKey", "coral"),
                loggedAtIso = o.optString("loggedAtIso", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun savePartnerBattery(entry: BatteryEntry?) {
        if (entry == null) {
            prefs.edit().remove("partner_battery").apply()
            return
        }
        val o = JSONObject().apply {
            put("partnerName", entry.partnerName)
            put("level", entry.level)
            put("isCharging", entry.isCharging)
            put("updatedAtIso", entry.updatedAtIso)
        }
        prefs.edit().putString("partner_battery", o.toString()).apply()
    }

    fun getPartnerBattery(): BatteryEntry? {
        val raw = prefs.getString("partner_battery", null) ?: return null
        return try {
            val o = JSONObject(raw)
            BatteryEntry(
                partnerName = o.optString("partnerName", partnerName),
                level = o.optInt("level", 0).coerceIn(0, 100),
                isCharging = o.optBoolean("isCharging", false),
                updatedAtIso = o.optString("updatedAtIso", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveNearestGoal(entry: GoalEntry?) {
        if (entry == null) {
            prefs.edit().remove("nearest_goal").apply()
            return
        }
        val o = JSONObject().apply {
            put("id", entry.id)
            put("title", entry.title)
            put("targetDate", entry.targetDate)
            put("photoUrl", entry.photoUrl)
        }
        prefs.edit().putString("nearest_goal", o.toString()).apply()
    }

    fun getNearestGoal(): GoalEntry? {
        val raw = prefs.getString("nearest_goal", null) ?: return null
        return try {
            val o = JSONObject(raw)
            GoalEntry(
                id = o.optString("id", ""),
                title = o.optString("title", ""),
                targetDate = o.optString("targetDate", ""),
                photoUrl = o.optString("photoUrl", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveCustomButtons(list: List<CustomButtonEntry>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("label", item.label)
                    put("emoji", item.emoji)
                    put("color", item.color)
                }
            )
        }
        prefs.edit().putString("custom_buttons", arr.toString()).apply()
    }

    fun getCustomButtons(): List<CustomButtonEntry> {
        val raw = prefs.getString("custom_buttons", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<CustomButtonEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(
                    CustomButtonEntry(
                        id = o.optString("id", ""),
                        label = o.optString("label", ""),
                        emoji = o.optString("emoji", "✨").ifBlank { "✨" },
                        color = o.optString("color", "rose").ifBlank { "rose" }
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveWidgetButtonIds(appWidgetId: Int, ids: List<String>) {
        val arr = JSONArray()
        ids.take(2).forEach { arr.put(it) }
        prefs.edit().putString("widget_btn_ids_$appWidgetId", arr.toString()).apply()
    }

    fun getWidgetButtonIds(appWidgetId: Int): List<String> {
        val raw = prefs.getString("widget_btn_ids_$appWidgetId", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i, "")
                if (id.isNotBlank()) result.add(id)
            }
            result.take(2)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun removeWidgetButtonIds(appWidgetId: Int) {
        prefs.edit().remove("widget_btn_ids_$appWidgetId").apply()
    }
}
