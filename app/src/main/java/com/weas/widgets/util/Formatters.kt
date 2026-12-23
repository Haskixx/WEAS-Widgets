package com.weas.widgets.util

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object Formatters {

    private val ruLocale = Locale("ru", "RU")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", ruLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", ruLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", ruLocale)

    fun pluralDays(n: Long): String {
        val absN = kotlin.math.abs(n) % 100
        val mod10 = absN % 10
        return when {
            absN in 11..19 -> "дней"
            mod10 == 1L -> "день"
            mod10 in 2..4 -> "дня"
            else -> "дней"
        }
    }

    fun calculateDaysTogether(anniversaryIso: String): Long? {
        if (anniversaryIso.isBlank()) return null
        return try {
            val datePart = anniversaryIso.take(10)
            val start = LocalDate.parse(datePart)
            val today = LocalDate.now()
            ChronoUnit.DAYS.between(start, today).coerceAtLeast(0L)
        } catch (_: Exception) {
            null
        }
    }

    fun formatStartDateShort(anniversaryIso: String): String {
        if (anniversaryIso.isBlank()) return ""
        return try {
            val start = LocalDate.parse(anniversaryIso.take(10))
            "с ${start.format(fullDateFormatter)}"
        } catch (_: Exception) {
            ""
        }
    }

    fun formatGoalCountdown(targetDateIso: String): String {
        if (targetDateIso.isBlank()) return "Без даты"
        return try {
            val target = LocalDate.parse(targetDateIso.take(10))
            val days = ChronoUnit.DAYS.between(LocalDate.now(), target)
            when {
                days <= 0L -> "Сегодня! ✨"
                days == 1L -> "Завтра"
                else -> "Через $days ${pluralDays(days)}"
            }
        } catch (_: Exception) {
            targetDateIso
        }
    }

    fun formatGoalDate(targetDateIso: String): String {
        if (targetDateIso.isBlank()) return ""
        return try {
            val target = LocalDate.parse(targetDateIso.take(10))
            target.format(fullDateFormatter)
        } catch (_: Exception) {
            targetDateIso
        }
    }

    fun formatRelativeTime(isoTimestamp: String): String {
        if (isoTimestamp.isBlank()) return ""
        return try {
            val instant = try {
                OffsetDateTime.parse(isoTimestamp).toInstant()
            } catch (_: Exception) {
                Instant.parse(isoTimestamp)
            }
            val now = Instant.now()
            val minutes = ChronoUnit.MINUTES.between(instant, now)
            val localThen = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault())
            val localNow = ZonedDateTime.ofInstant(now, ZoneId.systemDefault())
            when {
                minutes < 1 -> "только что"
                minutes < 60 -> "$minutes мин назад"
                localThen.toLocalDate() == localNow.toLocalDate() -> localThen.format(timeFormatter)
                localThen.toLocalDate() == localNow.toLocalDate().minusDays(1) -> "вчера"
                else -> localThen.format(shortDateFormatter)
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun formatCompactTime(isoTimestamp: String): String {
        if (isoTimestamp.isBlank()) return ""
        return try {
            val instant = try {
                OffsetDateTime.parse(isoTimestamp).toInstant()
            } catch (_: Exception) {
                Instant.parse(isoTimestamp)
            }
            val now = Instant.now()
            val minutes = ChronoUnit.MINUTES.between(instant, now)
            val localThen = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault())
            val localNow = ZonedDateTime.ofInstant(now, ZoneId.systemDefault())
            when {
                minutes < 1 -> "сейчас"
                minutes < 60 -> "${minutes}м"
                localThen.toLocalDate() == localNow.toLocalDate() -> localThen.format(timeFormatter)
                localThen.toLocalDate() == localNow.toLocalDate().minusDays(1) -> "вчера"
                else -> localThen.format(shortDateFormatter)
            }
        } catch (_: Exception) {
            ""
        }
    }
}
