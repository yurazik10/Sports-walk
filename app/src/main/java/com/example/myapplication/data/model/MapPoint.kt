package com.example.myapplication.data.model

enum class PointCondition(val label: String) {
    EXCELLENT("Отличное"),
    MEDIUM("Среднее"),
    BAD("Плохое")
}

data class MapPoint(
    val id: String,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val photoUri: String? = null,
    val hasLighting: Boolean = false,
    val condition: PointCondition = PointCondition.MEDIUM,
    val isQuietTraining: Boolean = false,
    val category: GroundType = GroundType.WORKOUT,
    val noiseLevel: NoiseLevel = NoiseLevel.MEDIUM,
    val hasBench: Boolean = false,
    val hasChangingRoom: Boolean = false,
    val discomfortVotes: Int = 0
)

enum class NoiseLevel(val label: String) {
    LOW("Низкий"),
    MEDIUM("Средний"),
    HIGH("Высокий")
}

