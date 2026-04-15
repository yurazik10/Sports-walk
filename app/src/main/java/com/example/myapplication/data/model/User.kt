package com.example.myapplication.data.model

data class User(
    val uid: String,
    val name: String,
    val avatar: String = "",
    val empathyScore: Int = 0,
    val reliabilityScore: Float = 1.0f,
    val badges: List<String> = emptyList(),
    val streakDays: Int = 0,
    val totalEvents: Int = 0
)
