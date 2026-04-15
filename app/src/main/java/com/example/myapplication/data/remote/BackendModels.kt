package com.example.myapplication.data.remote

data class RemoteUser(
    val id: Int,
    val email: String,
    val name: String,
    val city: String? = null,
    val avatarUrl: String?,
    val provider: String?,
    val age: Int?,
    val tnumber: String?,
    val rating: Int?,
    val totalVisited: Int,
    val totalEntries: Int,
    val empathyPoints: Int = 0,
    val reliabilityPoints: Int = 100,
    val scorePoints: Int = 0,
    val streakDays: Int = 0
)

data class RemoteMapPoint(
    val id: String,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val hasLighting: Boolean = false,
    val pointCondition: String = "MEDIUM",
    val isQuietTraining: Boolean = false,
    val groundCategory: String = "WORKOUT",
    val noiseLevel: String = "MEDIUM",
    val hasBench: Boolean = false,
    val hasChangingRoom: Boolean = false,
    val discomfortVotes: Int = 0,
    val trainingsCount: Int = 0,
    val totalDurationMinutes: Int = 0
)

data class RemoteEvent(
    val id: String,
    val creatorUserId: String,
    val mapPointId: String,
    val groundTitle: String,
    val groundAddress: String,
    val startTime: String,
    val durationMinutes: Int,
    val maxParticipants: Int,
    val skillLevel: String,
    val isQuiet: Boolean,
    val status: String,
    val activityType: String,
    val participantIds: List<String>
)

data class RemoteHistoryParticipant(
    val userId: String,
    val userName: String
)

data class RemoteFriendUser(
    val id: String,
    val name: String,
    val email: String,
    val city: String?,
    val avatarUrl: String?,
    val empathyPoints: Int,
    val reliabilityPoints: Int,
    val rating: Int,
    val relationStatus: String = "NONE"
)

data class RemoteFriendsState(
    val friends: List<RemoteFriendUser>,
    val incoming: List<RemoteFriendUser>,
    val outgoing: List<RemoteFriendUser>
)

data class RemoteEventHistory(
    val id: String,
    val creatorUserId: String,
    val mapPointId: String,
    val groundTitle: String,
    val groundAddress: String,
    val startTime: String,
    val endTime: String,
    val reviewDeadline: String,
    val durationMinutes: Int,
    val maxParticipants: Int,
    val skillLevel: String,
    val isQuiet: Boolean,
    val status: String,
    val activityType: String,
    val hasReview: Boolean,
    val reviewRequired: Boolean,
    val participants: List<RemoteHistoryParticipant>
)

data class AuthPayload(
    val token: String,
    val user: RemoteUser
)

sealed class BackendResult<out T> {
    data class Success<T>(val data: T) : BackendResult<T>()
    data class Error(val message: String) : BackendResult<Nothing>()
}
