package com.example.myapplication.data

import com.example.myapplication.data.model.*
import java.time.LocalDateTime

object MockData {

    val currentUser = User(
        uid = "user_1",
        name = "Алексей",
        empathyScore = 42,
        reliabilityScore = 0.87f,
        badges = listOf("Друг команды", "Первый тренер"),
        streakDays = 5,
        totalEvents = 12
    )

    val grounds = listOf(
        SportGround(
            id = "g1",
            title = "Воркаут-парк «Северный»",
            address = "ул. Ленина, 12",
            types = listOf(GroundType.WORKOUT, GroundType.PULLUP_BARS),
            hasLighting = true,
            hasBench = true,
            isVerified = true,
            safetyRating = 4.7f
        ),
        SportGround(
            id = "g2",
            title = "Площадка у стадиона",
            address = "пр. Победы, 5",
            types = listOf(GroundType.RUNNING, GroundType.STRETCHING),
            hasLighting = true,
            hasBench = false,
            isQuiet = true,
            isVerified = true,
            safetyRating = 4.3f
        ),
        SportGround(
            id = "g3",
            title = "Турники в сквере",
            address = "сквер им. Пушкина",
            types = listOf(GroundType.PULLUP_BARS),
            hasLighting = false,
            hasBench = true,
            isVerified = false,
            safetyRating = 3.8f
        ),
        SportGround(
            id = "g4",
            title = "Спорткомплекс «Олимп»",
            address = "ул. Спортивная, 8",
            types = listOf(GroundType.WORKOUT, GroundType.RUNNING, GroundType.STRETCHING),
            hasLighting = true,
            hasBench = true,
            hasChangingRoom = true,
            isVerified = true,
            safetyRating = 4.9f
        ),
        SportGround(
            id = "g5",
            title = "Беговая дорожка в парке",
            address = "Центральный парк",
            types = listOf(GroundType.RUNNING),
            hasLighting = false,
            hasBench = false,
            isQuiet = true,
            isVerified = false,
            safetyRating = 4.1f
        )
    )

    val initialEvents = listOf(
        Event(
            id = "e1",
            creatorUid = "user_2",
            groundId = "g1",
            groundTitle = "Воркаут-парк «Северный»",
            groundAddress = "ул. Ленина, 12",
            startTime = LocalDateTime.now().plusHours(2),
            durationMinutes = 60,
            maxParticipants = 5,
            currentParticipants = listOf("user_2", "user_3"),
            skillLevel = SkillLevel.BEGINNER
        ),
        Event(
            id = "e2",
            creatorUid = "user_4",
            groundId = "g2",
            groundTitle = "Площадка у стадиона",
            groundAddress = "пр. Победы, 5",
            startTime = LocalDateTime.now().plusHours(4),
            durationMinutes = 45,
            maxParticipants = 3,
            currentParticipants = listOf("user_4"),
            skillLevel = SkillLevel.INTERMEDIATE,
            isQuiet = true
        ),
        Event(
            id = "e3",
            creatorUid = "user_5",
            groundId = "g4",
            groundTitle = "Спорткомплекс «Олимп»",
            groundAddress = "ул. Спортивная, 8",
            startTime = LocalDateTime.now().plusHours(6),
            durationMinutes = 90,
            maxParticipants = 8,
            currentParticipants = listOf("user_5", "user_6", "user_7"),
            skillLevel = SkillLevel.ADVANCED
        ),
        Event(
            id = "e4",
            creatorUid = "user_2",
            groundId = "g1",
            groundTitle = "Воркаут-парк «Северный»",
            groundAddress = "ул. Ленина, 12",
            startTime = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0),
            durationMinutes = 60,
            maxParticipants = 4,
            currentParticipants = listOf("user_2"),
            skillLevel = SkillLevel.BEGINNER,
            isQuiet = true
        ),
        Event(
            id = "e5",
            creatorUid = "user_3",
            groundId = "g3",
            groundTitle = "Турники в сквере",
            groundAddress = "сквер им. Пушкина",
            startTime = LocalDateTime.now().plusDays(1).withHour(18).withMinute(30),
            durationMinutes = 45,
            maxParticipants = 6,
            currentParticipants = listOf("user_3", "user_8"),
            skillLevel = SkillLevel.INTERMEDIATE
        )
    )
}
