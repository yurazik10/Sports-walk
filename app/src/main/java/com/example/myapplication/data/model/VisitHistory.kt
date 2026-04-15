package com.example.myapplication.data.model

import java.time.LocalDateTime

data class VisitParticipant(
    val userId: String,
    val userName: String
)

data class VisitHistoryItem(
    val eventId: String,
    val mapPointId: String,
    val groundTitle: String,
    val groundAddress: String,
    val startTime: LocalDateTime,
    val endTime: LocalDateTime,
    val reviewDeadline: LocalDateTime,
    val durationMinutes: Int,
    val skillLevel: SkillLevel,
    val activityType: GroundType,
    val isQuiet: Boolean,
    val hasReview: Boolean,
    val reviewRequired: Boolean,
    val participants: List<VisitParticipant>
)

