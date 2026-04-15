package com.example.myapplication.data.model

import java.time.LocalDateTime

enum class SkillLevel(val label: String) {
    BEGINNER("Новичок"),
    INTERMEDIATE("Средний"),
    ADVANCED("Продвинутый")
}

enum class EventStatus(val label: String) {
    PLANNED("Запланирован"),
    COMPLETED("Завершен"),
    CANCELLED("Отменен")
}

data class Event(
    val id: String,
    val creatorUid: String,
    val groundId: String,
    val groundTitle: String,
    val groundAddress: String,
    val startTime: LocalDateTime,
    val durationMinutes: Int,
    val maxParticipants: Int,
    val currentParticipants: List<String>,
    val skillLevel: SkillLevel,
    val activityType: GroundType = GroundType.WORKOUT,
    val isQuiet: Boolean = false,
    val status: EventStatus = EventStatus.PLANNED
)

