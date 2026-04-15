package com.example.myapplication.data.model

data class FriendProfile(
    val id: String,
    val name: String,
    val email: String,
    val city: String?,
    val avatarUrl: String?,
    val empathyPoints: Int,
    val reliabilityPoints: Int,
    val rating: Int,
    val relationStatus: FriendRelationStatus = FriendRelationStatus.NONE
)

data class FriendsState(
    val friends: List<FriendProfile> = emptyList(),
    val incoming: List<FriendProfile> = emptyList(),
    val outgoing: List<FriendProfile> = emptyList()
)

enum class FriendRelationStatus {
    NONE,
    OUTGOING_PENDING,
    INCOMING_PENDING,
    ACCEPTED,
    DECLINED,
    BLOCKED
}
