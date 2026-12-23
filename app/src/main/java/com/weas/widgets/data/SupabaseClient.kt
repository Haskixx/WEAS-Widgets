package com.weas.widgets.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class SupabaseClient(private val context: Context) {

    private val prefs = PrefsStore(context)

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val tokenLock = Any()

        private val http = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        fun goalThumbFile(context: Context): File = File(context.cacheDir, "weas_goal_thumb.png")
    }

    fun signIn(url: String, anonKey: String, email: String, password: String): Result<Unit> {
        return try {
            val cleanUrl = url.trim().trimEnd('/')
            val cleanKey = anonKey.trim()
            val bodyJson = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            val request = Request.Builder()
                .url("$cleanUrl/auth/v1/token?grant_type=password")
                .header("apikey", cleanKey)
                .header("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = try {
                        val j = JSONObject(text)
                        j.optString("error_description").ifBlank {
                            j.optString("msg").ifBlank { "Ошибка входа (${resp.code})" }
                        }
                    } catch (_: Exception) {
                        "Ошибка входа (${resp.code})"
                    }
                    return Result.failure(IllegalStateException(errMsg))
                }
                val json = JSONObject(text)
                val access = json.getString("access_token")
                val refresh = json.getString("refresh_token")
                val expiresIn = json.optLong("expires_in", 3600L)
                val userObj = json.getJSONObject("user")
                val uid = userObj.getString("id")

                prefs.supabaseUrl = cleanUrl
                prefs.supabaseAnonKey = cleanKey
                prefs.email = email.trim()
                prefs.userId = uid
                prefs.accessToken = access
                prefs.refreshToken = refresh
                prefs.tokenExpiresAtSec = Instant.now().epochSecond + expiresIn - 60L
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun ensureValidAccessToken(forceRefresh: Boolean = false): String? {
        synchronized(tokenLock) {
            if (!prefs.isLoggedIn()) return null
            val nowSec = Instant.now().epochSecond
            if (!forceRefresh && prefs.accessToken.isNotBlank() && nowSec < prefs.tokenExpiresAtSec) {
                return prefs.accessToken
            }

            val bodyJson = JSONObject().apply {
                put("refresh_token", prefs.refreshToken)
            }
            val request = Request.Builder()
                .url("${prefs.supabaseUrl}/auth/v1/token?grant_type=refresh_token")
                .header("apikey", prefs.supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
                .build()

            return try {
                http.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return null
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val newAccess = json.getString("access_token")
                    val newRefresh = json.optString("refresh_token", prefs.refreshToken)
                    val expiresIn = json.optLong("expires_in", 3600L)
                    prefs.accessToken = newAccess
                    prefs.refreshToken = newRefresh
                    prefs.tokenExpiresAtSec = Instant.now().epochSecond + expiresIn - 60L
                    newAccess
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun authedGet(pathAndQuery: String): String? {
        var token = ensureValidAccessToken(false) ?: return null
        repeat(2) { attempt ->
            val req = Request.Builder()
                .url("${prefs.supabaseUrl}/rest/v1/$pathAndQuery")
                .header("apikey", prefs.supabaseAnonKey)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.code == 401 && attempt == 0) {
                    token = ensureValidAccessToken(true) ?: return null
                } else if (resp.isSuccessful) {
                    return resp.body?.string()
                } else {
                    return null
                }
            }
        }
        return null
    }

    private fun authedPost(pathAndQuery: String, jsonBody: String, preferHeader: String): Boolean {
        var token = ensureValidAccessToken(false) ?: return false
        repeat(2) { attempt ->
            val req = Request.Builder()
                .url("${prefs.supabaseUrl}/rest/v1/$pathAndQuery")
                .header("apikey", prefs.supabaseAnonKey)
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .header("Prefer", preferHeader)
                .post(jsonBody.toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.code == 401 && attempt == 0) {
                    token = ensureValidAccessToken(true) ?: return false
                } else {
                    return resp.isSuccessful
                }
            }
        }
        return false
    }

    fun pressButton(buttonId: String): Boolean {
        if (!prefs.isLoggedIn() || buttonId.isBlank()) return false
        val payload = JSONObject().apply {
            put("button_id", buttonId)
            put("pressed_by", prefs.userId)
            put("pressed_at", Instant.now().toString())
        }
        return authedPost("button_presses", payload.toString(), "return=minimal")
    }

    fun fetchCustomButtonsOnly(): List<CustomButtonEntry> {
        val raw = authedGet("custom_buttons?select=id,label,emoji,color&order=created_at.asc")
            ?: return prefs.getCustomButtons()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<CustomButtonEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    CustomButtonEntry(
                        id = o.optString("id", ""),
                        label = o.optString("label", ""),
                        emoji = o.optString("emoji", "✨").ifBlank { "✨" },
                        color = o.optString("color", "rose").ifBlank { "rose" }
                    )
                )
            }
            prefs.saveCustomButtons(list)
            list
        } catch (_: Exception) {
            prefs.getCustomButtons()
        }
    }

    fun syncAll(): Boolean {
        if (!prefs.isLoggedIn()) return false
        return try {
            val myId = prefs.userId

            // 1. Profiles (names for me & partner)
            authedGet("profiles?select=id,name")?.let { raw ->
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val pid = o.optString("id", "")
                    val name = o.optString("name", "").trim()
                    if (pid == myId) {
                        prefs.myName = name.ifBlank { "Я" }
                    } else if (pid.isNotBlank()) {
                        prefs.partnerName = name.ifBlank { "Партнёр" }
                    }
                }
            }

            // 2. Anniversary date from couple_settings
            authedGet("couple_settings?select=anniversary_date&limit=1")?.let { raw ->
                val arr = JSONArray(raw)
                if (arr.length() > 0) {
                    val date = arr.getJSONObject(0).optString("anniversary_date", "")
                    if (date.isNotBlank() && date != "null") {
                        prefs.anniversaryDate = date
                    }
                }
            }

            // 3. Mood types + latest mood logs for both partners
            val moodTypes = mutableMapOf<String, Triple<String, String, String>>()
            authedGet("mood_types?select=id,label,emoji,color_key")?.let { raw ->
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    moodTypes[o.optString("id")] = Triple(
                        o.optString("label", ""),
                        o.optString("emoji", "✨").ifBlank { "✨" },
                        o.optString("color_key", "coral").ifBlank { "coral" }
                    )
                }
            }

            authedGet("mood_logs?select=user_id,mood_id,logged_at&order=logged_at.desc&limit=40")?.let { raw ->
                val arr = JSONArray(raw)
                var foundMe = false
                var foundPartner = false
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val uid = o.optString("user_id", "")
                    val mid = o.optString("mood_id", "")
                    val loggedAt = o.optString("logged_at", "")
                    val type = moodTypes[mid] ?: continue

                    if (uid == myId && !foundMe) {
                        prefs.saveMood(
                            isPartner = false,
                            entry = MoodEntry(prefs.myName, type.second, type.first, type.third, loggedAt)
                        )
                        foundMe = true
                    } else if (uid != myId && uid.isNotBlank() && !foundPartner) {
                        prefs.saveMood(
                            isPartner = true,
                            entry = MoodEntry(prefs.partnerName, type.second, type.first, type.third, loggedAt)
                        )
                        foundPartner = true
                    }
                    if (foundMe && foundPartner) break
                }
                if (!foundMe) prefs.saveMood(false, null)
                if (!foundPartner) prefs.saveMood(true, null)
            }

            // 4. Partner Battery (strictly READ-ONLY from Supabase, never uploads device battery)
            authedGet("battery_status?select=user_id,level,is_charging,updated_at")?.let { raw ->
                val arr = JSONArray(raw)
                var foundPartnerBattery = false
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val uid = o.optString("user_id", "")
                    if (uid.isNotBlank() && uid != myId) {
                        prefs.savePartnerBattery(
                            BatteryEntry(
                                partnerName = prefs.partnerName,
                                level = o.optInt("level", 0).coerceIn(0, 100),
                                isCharging = o.optBoolean("is_charging", false),
                                updatedAtIso = o.optString("updated_at", "")
                            )
                        )
                        foundPartnerBattery = true
                        break
                    }
                }
                if (!foundPartnerBattery) prefs.savePartnerBattery(null)
            }

            // 5. Nearest Goal (is_completed = false and target_date >= today)
            val today = LocalDate.now().toString()
            authedGet("goals?select=id,title,target_date,photo_url&is_completed=eq.false&target_date=gte.$today&order=target_date.asc&limit=1")?.let { raw ->
                val arr = JSONArray(raw)
                if (arr.length() > 0) {
                    val o = arr.getJSONObject(0)
                    val photoUrl = o.optString("photo_url", "").let { if (it == "null") "" else it }
                    val goal = GoalEntry(
                        id = o.optString("id", ""),
                        title = o.optString("title", ""),
                        targetDate = o.optString("target_date", ""),
                        photoUrl = photoUrl
                    )
                    val prev = prefs.getNearestGoal()
                    prefs.saveNearestGoal(goal)
                    if (photoUrl.isNotBlank()) {
                        if (prev?.photoUrl != photoUrl || !goalThumbFile(context).exists()) {
                            downloadRoundedThumb(photoUrl, goalThumbFile(context))
                        } else Unit
                    } else {
                        goalThumbFile(context).delete()
                    }
                } else {
                    prefs.saveNearestGoal(null)
                    goalThumbFile(context).delete()
                }
            }

            // 6. Custom buttons
            fetchCustomButtonsOnly()

            prefs.lastSyncIso = Instant.now().toString()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun downloadRoundedThumb(url: String, dest: File) {
        try {
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return
                val bytes = resp.body?.bytes() ?: return
                val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
                val size = 120
                val minSide = minOf(src.width, src.height)
                val x = (src.width - minSide) / 2
                val y = (src.height - minSide) / 2
                val cropped = Bitmap.createBitmap(src, x, y, minSide, minSide)
                val scaled = Bitmap.createScaledBitmap(cropped, size, size, true)

                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                val rect = Rect(0, 0, size, size)
                val rectF = RectF(rect)
                canvas.drawRoundRect(rectF, 24f, 24f, paint)
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                canvas.drawBitmap(scaled, rect, rect, paint)

                FileOutputStream(dest).use { fos ->
                    out.compress(Bitmap.CompressFormat.PNG, 90, fos)
                }
                src.recycle()
                if (cropped != src) cropped.recycle()
                if (scaled != cropped) scaled.recycle()
                out.recycle()
            }
        } catch (_: Exception) {
            // Ignore thumbnail errors quietly
        }
    }
}
