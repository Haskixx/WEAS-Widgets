package com.weas.widgets.data

data class MoodEntry(
    val userName: String,
    val emoji: String,
    val label: String,
    val colorKey: String,
    val loggedAtIso: String
)

data class BatteryEntry(
    val partnerName: String,
    val level: Int,
    val isCharging: Boolean,
    val updatedAtIso: String
)

data class GoalEntry(
    val id: String,
    val title: String,
    val targetDate: String,
    val photoUrl: String
)

data class CustomButtonEntry(
    val id: String,
    val label: String,
    val emoji: String,
    val color: String
)
