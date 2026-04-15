package com.example.myapplication.data.remote

import org.json.JSONArray
import org.json.JSONObject

object CommunityApiService {

    suspend fun getFriendsState(token: String): BackendResult<RemoteFriendsState> {
        return safeCall {
            val response = BackendApi.postJson("friends/list.php", JSONObject(), token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Friends request failed"))
            }
            val friends = response.optJSONArray("friends").toRemoteFriendList()
            val incoming = response.optJSONArray("incoming").toRemoteFriendList()
            val outgoing = response.optJSONArray("outgoing").toRemoteFriendList()
            BackendResult.Success(
                RemoteFriendsState(
                    friends = friends,
                    incoming = incoming,
                    outgoing = outgoing
                )
            )
        }
    }

    suspend fun searchUsers(token: String, query: String, limit: Int = 20): BackendResult<List<RemoteFriendUser>> {
        return safeCall {
            val payload = JSONObject()
                .put("query", query)
                .put("limit", limit)
            val response = BackendApi.postJson("friends/search.php", payload, token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Search failed"))
            }
            BackendResult.Success(response.optJSONArray("users").toRemoteFriendList())
        }
    }

    suspend fun sendFriendRequest(token: String, targetUserId: String): BackendResult<Unit> {
        return safeCall {
            val payload = JSONObject().put("target_user_id", extractIntId(targetUserId))
            val response = BackendApi.postJson("friends/send.php", payload, token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Send request failed"))
        }
    }

    suspend fun respondFriendRequest(token: String, fromUserId: String, accept: Boolean): BackendResult<Unit> {
        return safeCall {
            val payload = JSONObject()
                .put("from_user_id", extractIntId(fromUserId))
                .put("action", if (accept) "accept" else "decline")
            val response = BackendApi.postJson("friends/respond.php", payload, token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Respond request failed"))
        }
    }

    suspend fun removeFriend(token: String, userId: String): BackendResult<Unit> {
        return safeCall {
            val payload = JSONObject().put("user_id", extractIntId(userId))
            val response = BackendApi.postJson("friends/remove.php", payload, token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Remove friend failed"))
        }
    }

    suspend fun getMapPoints(token: String): BackendResult<List<RemoteMapPoint>> {
        return safeCall {
            val response = BackendApi.postJson("map/list.php", JSONObject(), token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Map points request failed"))
            }
            val arr = response.optJSONArray("points")
            val points = mutableListOf<RemoteMapPoint>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val point = arr.optJSONObject(i) ?: continue
                    points += point.toRemoteMapPoint()
                }
            }
            BackendResult.Success(points)
        }
    }

    suspend fun createMapPoint(
        token: String,
        point: RemoteMapPoint
    ): BackendResult<RemoteMapPoint> {
        return safeCall {
            val payload = JSONObject()
                .put("title", point.title)
                .put("address", point.address)
                .put("latitude", point.latitude)
                .put("longitude", point.longitude)
                .put("photo_url", point.photoUrl)
                .put("has_lighting", point.hasLighting)
                .put("point_condition", point.pointCondition)
                .put("is_quiet_training", point.isQuietTraining)
                .put("ground_category", point.groundCategory)
                .put("noise_level", point.noiseLevel)
                .put("has_bench", point.hasBench)
                .put("has_changing_room", point.hasChangingRoom)
            if (!point.photoBase64.isNullOrBlank()) {
                payload.put("photo_base64", point.photoBase64)
            }

            val response = BackendApi.postJson("map/create.php", payload, token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Create point failed"))
            }
            val created = response.optJSONObject("point")
                ?: return@safeCall BackendResult.Error("Created point payload missing")
            BackendResult.Success(created.toRemoteMapPoint())
        }
    }

    suspend fun getEvents(token: String): BackendResult<List<RemoteEvent>> {
        return safeCall {
            val payload = JSONObject().put("status", "PLANNED")
            val response = BackendApi.postJson("events/list.php", payload, token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Events request failed"))
            }
            val arr = response.optJSONArray("events")
            val events = mutableListOf<RemoteEvent>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val event = arr.optJSONObject(i) ?: continue
                    events += event.toRemoteEvent()
                }
            }
            BackendResult.Success(events)
        }
    }

    suspend fun createEvent(
        token: String,
        mapPointId: String,
        startTimeIso: String,
        durationMinutes: Int,
        maxParticipants: Int,
        skillLevel: String,
        isQuiet: Boolean,
        activityType: String
    ): BackendResult<RemoteEvent> {
        return safeCall {
            val payload = JSONObject()
                .put("map_point_id", extractIntId(mapPointId))
                .put("start_time", startTimeIso)
                .put("duration_minutes", durationMinutes)
                .put("max_participants", maxParticipants)
                .put("skill_level", skillLevel)
                .put("is_quiet", isQuiet)
                .put("activity_type", activityType)

            val response = BackendApi.postJson("events/create.php", payload, token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Create event failed"))
            }
            val event = response.optJSONObject("event")
                ?: return@safeCall BackendResult.Error("Created event payload missing")
            BackendResult.Success(event.toRemoteEvent())
        }
    }

    suspend fun joinEvent(token: String, eventId: String): BackendResult<Unit> {
        return safeCall {
            val payload = JSONObject().put("event_id", extractIntId(eventId))
            val response = BackendApi.postJson("events/join.php", payload, token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Join failed"))
        }
    }

    suspend fun leaveEvent(token: String, eventId: String): BackendResult<Unit> {
        return safeCall {
            val payload = JSONObject().put("event_id", extractIntId(eventId))
            val response = BackendApi.postJson("events/leave.php", payload, token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Leave failed"))
        }
    }

    suspend fun deleteEvent(token: String, eventId: String): BackendResult<Unit> {
        return safeCall {
            val payload = JSONObject().put("event_id", extractIntId(eventId))
            val response = BackendApi.postJson("events/delete.php", payload, token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Delete failed"))
        }
    }

    suspend fun getEventHistory(token: String, limit: Int = 30): BackendResult<List<RemoteEventHistory>> {
        return safeCall {
            val payload = JSONObject().put("limit", limit)
            val response = BackendApi.postJson("events/history.php", payload, token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "History request failed"))
            }
            val arr = response.optJSONArray("history")
            val history = mutableListOf<RemoteEventHistory>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    history += item.toRemoteEventHistory()
                }
            }
            BackendResult.Success(history)
        }
    }

    suspend fun submitEventReview(
        token: String,
        eventId: String,
        mapPointId: String,
        comment: String,
        photoUrl: String?,
        checkInLat: Double?,
        checkInLng: Double?,
        placeLightingRating: Int,
        placeConditionRating: Int,
        placeNoiseRating: Int,
        participantFeedbackJson: String,
        feltDiscomfort: Boolean
    ): BackendResult<Unit> {
        return safeCall {
            val payload = JSONObject()
                .put("event_id", extractIntId(eventId))
                .put("map_point_id", extractIntId(mapPointId))
                .put("comment", comment)
                .put("photo_url", photoUrl ?: "")
                .put("place_lighting_rating", placeLightingRating)
                .put("place_condition_rating", placeConditionRating)
                .put("place_noise_rating", placeNoiseRating)
                .put("felt_discomfort", feltDiscomfort)

            val feedbackArray = runCatching { JSONArray(participantFeedbackJson) }.getOrNull()
            if (feedbackArray != null) payload.put("participant_feedback", feedbackArray)
            else payload.put("participant_feedback", participantFeedbackJson)
            if (checkInLat != null) payload.put("check_in_lat", checkInLat)
            if (checkInLng != null) payload.put("check_in_lng", checkInLng)

            val response = BackendApi.postJson("events/review.php", payload, token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Review submit failed"))
        }
    }

    private fun JSONObject.toRemoteMapPoint(): RemoteMapPoint {
        return RemoteMapPoint(
            id = optInt("id").toString(),
            title = optString("title"),
            address = optString("address"),
            latitude = optDouble("latitude"),
            longitude = optDouble("longitude"),
            photoUrl = BackendApi.normalizeMediaUrl(optString("photo_url").ifBlank { null }),
            hasLighting = optInt("has_lighting", 0) == 1,
            pointCondition = optString("point_condition", "MEDIUM"),
            isQuietTraining = optInt("is_quiet_training", 0) == 1,
            groundCategory = optString("ground_category", "WORKOUT"),
            noiseLevel = optString("noise_level", "MEDIUM"),
            hasBench = optInt("has_bench", 0) == 1,
            hasChangingRoom = optInt("has_changing_room", 0) == 1,
            discomfortVotes = optInt("discomfort_votes", 0),
            trainingsCount = optInt("trainings_count", 0),
            totalDurationMinutes = optInt("total_duration_minutes", 0)
        )
    }

    private fun JSONObject.toRemoteEvent(): RemoteEvent {
        val participantsRaw = optString("participant_ids", "")
        val participants = participantsRaw.split(',')
            .mapNotNull { it.trim().takeIf { value -> value.isNotBlank() } }
            .map { "user_$it" }
            .distinct()

        return RemoteEvent(
            id = optInt("id").toString(),
            creatorUserId = "user_${optInt("creator_user_id")}",
            mapPointId = optInt("map_point_id").toString(),
            groundTitle = optString("ground_title"),
            groundAddress = optString("ground_address"),
            startTime = optString("start_time"),
            durationMinutes = optInt("duration_minutes"),
            maxParticipants = optInt("max_participants"),
            skillLevel = optString("skill_level", "BEGINNER"),
            isQuiet = optInt("is_quiet", 0) == 1,
            status = optString("status", "PLANNED"),
            activityType = optString("activity_type", "WORKOUT"),
            participantIds = participants
        )
    }

    private fun JSONObject.toRemoteEventHistory(): RemoteEventHistory {
        val participants = mutableListOf<RemoteHistoryParticipant>()
        val arr = optJSONArray("participants")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                participants += RemoteHistoryParticipant(
                    userId = "user_${item.optInt("user_id")}",
                    userName = item.optString("name", "")
                )
            }
        }

        return RemoteEventHistory(
            id = optInt("id").toString(),
            creatorUserId = "user_${optInt("creator_user_id")}",
            mapPointId = optInt("map_point_id").toString(),
            groundTitle = optString("ground_title"),
            groundAddress = optString("ground_address"),
            startTime = optString("start_time"),
            endTime = optString("end_time"),
            reviewDeadline = optString("review_deadline"),
            durationMinutes = optInt("duration_minutes"),
            maxParticipants = optInt("max_participants"),
            skillLevel = optString("skill_level", "BEGINNER"),
            isQuiet = optInt("is_quiet", 0) == 1,
            status = optString("status", "COMPLETED"),
            activityType = optString("activity_type", "WORKOUT"),
            hasReview = (optString("has_review", "0") == "1") || optBoolean("has_review", false),
            reviewRequired = (optString("review_required", "0") == "1") || optBoolean("review_required", false),
            participants = participants
        )
    }

    private fun JSONArray?.toRemoteFriendList(): List<RemoteFriendUser> {
        if (this == null) return emptyList()
        val out = mutableListOf<RemoteFriendUser>()
        for (i in 0 until length()) {
            val item = optJSONObject(i) ?: continue
            out += item.toRemoteFriendUser()
        }
        return out
    }

    private fun JSONObject.toRemoteFriendUser(): RemoteFriendUser {
        return RemoteFriendUser(
            id = "user_${optInt("id")}",
            name = optString("name", ""),
            email = optString("email", ""),
            city = optString("city").ifBlank { null },
            avatarUrl = BackendApi.normalizeMediaUrl(optString("avatar_url").ifBlank { null }),
            empathyPoints = optInt("empathy_points", 0),
            reliabilityPoints = optInt("reliability_points", 100),
            rating = optInt("rating", 0),
            relationStatus = optString("relation_status", "NONE")
        )
    }

    private inline fun <T> safeCall(block: () -> BackendResult<T>): BackendResult<T> {
        return try {
            block()
        } catch (e: Exception) {
            BackendResult.Error(e.message ?: "Network error")
        }
    }

    private fun extractIntId(value: String): Int {
        return value.toIntOrNull()
            ?: value.filter { it.isDigit() }.toIntOrNull()
            ?: 0
    }
}
