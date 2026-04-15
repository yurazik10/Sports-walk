package com.example.myapplication.data.model

enum class GroundType(val label: String, val emoji: String) {
    WORKOUT("Воркаут", "🏋"),
    PULLUP_BARS("Турники", "🤸"),
    RUNNING("Бег", "🏃"),
    STRETCHING("Растяжка", "🧘")
}

data class SportGround(
    val id: String,
    val title: String,
    val address: String,
    val types: List<GroundType>,
    val hasLighting: Boolean = false,
    val hasBench: Boolean = false,
    val hasChangingRoom: Boolean = false,
    val isQuiet: Boolean = false,
    val isVerified: Boolean = false,
    val safetyRating: Float = 4.0f
)
