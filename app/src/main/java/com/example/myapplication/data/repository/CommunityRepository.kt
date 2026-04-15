package com.example.myapplication.data.repository

import android.content.Context
import com.example.myapplication.data.AppState
import com.example.myapplication.data.model.Event
import com.example.myapplication.data.model.EventStatus
import com.example.myapplication.data.model.FriendProfile
import com.example.myapplication.data.model.FriendRelationStatus
import com.example.myapplication.data.model.FriendsState
import com.example.myapplication.data.model.GroundType
import com.example.myapplication.data.model.MapPoint
import com.example.myapplication.data.model.NoiseLevel
import com.example.myapplication.data.model.PointCondition
import com.example.myapplication.data.model.SkillLevel
import com.example.myapplication.data.model.VisitHistoryItem
import com.example.myapplication.data.model.VisitParticipant
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.remote.CommunityApiService
import com.example.myapplication.data.remote.ImageUploadUtil
import com.example.myapplication.data.remote.RemoteEvent
import com.example.myapplication.data.remote.RemoteEventHistory
import com.example.myapplication.data.remote.RemoteFriendUser
import com.example.myapplication.data.remote.RemoteFriendsState
import com.example.myapplication.data.remote.RemoteMapPoint
import com.example.myapplication.notifications.NotificationHelper
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONObject

object CommunityRepository {

    suspend fun getFriendsState(context: Context): BackendResult<FriendsState> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return when (val result = CommunityApiService.getFriendsState(token)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> BackendResult.Success(result.data.toFriendsState())
        }
    }

    suspend fun searchUsers(context: Context, query: String, limit: Int = 20): BackendResult<List<FriendProfile>> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return when (val result = CommunityApiService.searchUsers(token, query, limit)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> BackendResult.Success(result.data.map { it.toFriendProfile() })
        }
    }

    suspend fun sendFriendRequest(context: Context, targetUserId: String): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return CommunityApiService.sendFriendRequest(token, targetUserId)
    }

    suspend fun respondFriendRequest(context: Context, fromUserId: String, accept: Boolean): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return CommunityApiService.respondFriendRequest(token, fromUserId, accept)
    }

    suspend fun removeFriend(context: Context, userId: String): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return CommunityApiService.removeFriend(token, userId)
    }

    suspend fun syncAll(context: Context): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")

        val points = when (val pointsResult = CommunityApiService.getMapPoints(token)) {
            is BackendResult.Error -> null
            is BackendResult.Success -> pointsResult.data
        }

        val remoteEvents = when (val eventsResult = CommunityApiService.getEvents(token)) {
            is BackendResult.Error -> return eventsResult
            is BackendResult.Success -> eventsResult.data
        }

        if (points != null) {
            AppState.replaceMapPoints(points.map { it.toMapPoint() })
        }

        val events = remoteEvents.map { it.toEvent() }
        AppState.replaceEvents(events)

        val friendNamesById = when (val friendsResult = CommunityApiService.getFriendsState(token)) {
            is BackendResult.Error -> emptyMap()
            is BackendResult.Success -> friendsResult.data.friends.associate { it.id to it.name }
        }

        NotificationHelper.notifyAboutNewFriendEvents(
            context = context,
            events = events,
            friendNamesById = friendNamesById,
            currentUserId = AppState.currentUserId,
            notificationsEnabled = AppState.notificationsEnabled
        )

        return BackendResult.Success(Unit)
    }

    suspend fun createMapPoint(context: Context, point: MapPoint): BackendResult<MapPoint> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")

        val sourcePhoto = point.photoUri
        val remotePhotoUrl = sourcePhoto?.takeIf { ImageUploadUtil.isRemoteUrl(it) }
        val photoBase64 = if (!sourcePhoto.isNullOrBlank() && remotePhotoUrl == null) {
            ImageUploadUtil.uriToBase64(context, sourcePhoto)
                ?: return BackendResult.Error("Не удалось подготовить фото площадки")
        } else {
            null
        }

        val request = RemoteMapPoint(
            id = point.id,
            title = point.title,
            address = point.address,
            latitude = point.latitude,
            longitude = point.longitude,
            photoUrl = remotePhotoUrl,
            photoBase64 = photoBase64,
            hasLighting = point.hasLighting,
            pointCondition = point.condition.name,
            isQuietTraining = point.isQuietTraining,
            groundCategory = point.category.name,
            noiseLevel = point.noiseLevel.name,
            hasBench = point.hasBench,
            hasChangingRoom = point.hasChangingRoom,
            discomfortVotes = point.discomfortVotes
        )

        return when (val result = CommunityApiService.createMapPoint(token, request)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                val created = result.data.toMapPoint()
                AppState.addMapPoint(created)
                BackendResult.Success(created)
            }
        }
    }

    suspend fun createEvent(
        context: Context,
        mapPointId: String,
        startDateTime: LocalDateTime,
        durationMinutes: Int,
        maxParticipants: Int,
        skillLevel: SkillLevel,
        isQuiet: Boolean,
        activityType: GroundType
    ): BackendResult<Event> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")

        return when (
            val result = CommunityApiService.createEvent(
                token = token,
                mapPointId = mapPointId,
                startTimeIso = startDateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                durationMinutes = durationMinutes,
                maxParticipants = maxParticipants,
                skillLevel = skillLevel.name,
                isQuiet = isQuiet,
                activityType = activityType.name
            )
        ) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                val created = result.data.toEvent()
                AppState.addEvent(created)
                AppState.joinEvent(created.id)
                syncAll(context)
                BackendResult.Success(created)
            }
        }
    }

    suspend fun joinEvent(context: Context, eventId: String): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return when (val result = CommunityApiService.joinEvent(token, eventId)) {
            is BackendResult.Error -> {
                if (result.message.contains("already joined", ignoreCase = true)) {
                    when (val sync = syncAll(context)) {
                        is BackendResult.Success -> BackendResult.Success(Unit)
                        is BackendResult.Error -> sync
                    }
                } else {
                    result
                }
            }
            is BackendResult.Success -> {
                syncAll(context)
                BackendResult.Success(Unit)
            }
        }
    }

    suspend fun leaveEvent(context: Context, eventId: String): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return when (val result = CommunityApiService.leaveEvent(token, eventId)) {
            is BackendResult.Error -> {
                if (result.message.contains("not joined", ignoreCase = true) ||
                    result.message.contains("не запис", ignoreCase = true)
                ) {
                    when (val sync = syncAll(context)) {
                        is BackendResult.Success -> BackendResult.Success(Unit)
                        is BackendResult.Error -> sync
                    }
                } else {
                    result
                }
            }
            is BackendResult.Success -> {
                syncAll(context)
                BackendResult.Success(Unit)
            }
        }
    }

    suspend fun deleteEvent(context: Context, eventId: String): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return when (val result = CommunityApiService.deleteEvent(token, eventId)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                syncAll(context)
                BackendResult.Success(Unit)
            }
        }
    }

    suspend fun getVisitHistory(context: Context): BackendResult<List<VisitHistoryItem>> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")
        return when (val result = CommunityApiService.getEventHistory(token)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> BackendResult.Success(result.data.map { it.toVisitHistoryItem() })
        }
    }

    suspend fun submitVisitReview(
        context: Context,
        eventId: String,
        mapPointId: String,
        comment: String,
        photoUrl: String?,
        checkInLat: Double?,
        checkInLng: Double?,
        lightingRating: Int,
        conditionRating: Int,
        noiseRating: Int,
        participantFeedback: Map<String, Map<String, Boolean>>,
        feltDiscomfort: Boolean
    ): BackendResult<Unit> {
        val token = AuthRepository.getToken(context)
            ?: return BackendResult.Error("No auth token")

        val feedbackArray = JSONArray()
        participantFeedback.forEach { (userId, values) ->
            val item = JSONObject()
                .put("user_id", userId.filter { it.isDigit() }.toIntOrNull() ?: 0)
                .put("was_present", values["was_present"] == true)
                .put("helpful", values["helpful"] == true)
                .put("polite", values["polite"] == true)
            feedbackArray.put(item)
        }

        return when (
            val result = CommunityApiService.submitEventReview(
                token = token,
                eventId = eventId,
                mapPointId = mapPointId,
                comment = comment,
                photoUrl = photoUrl,
                checkInLat = checkInLat,
                checkInLng = checkInLng,
                placeLightingRating = lightingRating,
                placeConditionRating = conditionRating,
                placeNoiseRating = noiseRating,
                participantFeedbackJson = feedbackArray.toString(),
                feltDiscomfort = feltDiscomfort
            )
        ) {
            is BackendResult.Error -> result
            is BackendResult.Success -> BackendResult.Success(Unit)
        }
    }

    private fun RemoteMapPoint.toMapPoint(): MapPoint {
        return MapPoint(
            id = id,
            title = title,
            address = address,
            latitude = latitude,
            longitude = longitude,
            photoUri = photoUrl,
            hasLighting = hasLighting,
            condition = parsePointCondition(pointCondition),
            isQuietTraining = isQuietTraining,
            category = parseGroundType(groundCategory),
            noiseLevel = parseNoiseLevel(noiseLevel),
            hasBench = hasBench,
            hasChangingRoom = hasChangingRoom,
            discomfortVotes = discomfortVotes
        )
    }

    private fun RemoteEvent.toEvent(): Event {
        return Event(
            id = id,
            creatorUid = creatorUserId,
            groundId = mapPointId,
            groundTitle = groundTitle,
            groundAddress = groundAddress,
            startTime = parseDateTime(startTime),
            durationMinutes = durationMinutes,
            maxParticipants = maxParticipants,
            currentParticipants = participantIds.distinct(),
            skillLevel = parseSkillLevel(skillLevel),
            activityType = parseGroundType(activityType),
            isQuiet = isQuiet,
            status = parseEventStatus(status)
        )
    }

    private fun RemoteEventHistory.toVisitHistoryItem(): VisitHistoryItem {
        return VisitHistoryItem(
            eventId = id,
            mapPointId = mapPointId,
            groundTitle = groundTitle,
            groundAddress = groundAddress,
            startTime = parseDateTime(startTime),
            endTime = parseDateTime(endTime),
            reviewDeadline = parseDateTime(reviewDeadline),
            durationMinutes = durationMinutes,
            skillLevel = parseSkillLevel(skillLevel),
            activityType = parseGroundType(activityType),
            isQuiet = isQuiet,
            hasReview = hasReview,
            reviewRequired = reviewRequired,
            participants = participants.map {
                VisitParticipant(userId = it.userId, userName = it.userName)
            }
        )
    }

    private fun RemoteFriendUser.toFriendProfile(): FriendProfile {
        return FriendProfile(
            id = id,
            name = name,
            email = email,
            city = city,
            avatarUrl = avatarUrl,
            empathyPoints = empathyPoints,
            reliabilityPoints = reliabilityPoints,
            rating = rating,
            relationStatus = parseFriendRelationStatus(relationStatus)
        )
    }

    private fun RemoteFriendsState.toFriendsState(): FriendsState {
        return FriendsState(
            friends = friends.map { it.toFriendProfile() },
            incoming = incoming.map { it.toFriendProfile() },
            outgoing = outgoing.map { it.toFriendProfile() }
        )
    }

    private fun parseDateTime(value: String): LocalDateTime {
        return try {
            LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        } catch (_: DateTimeParseException) {
            try {
                LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
            } catch (_: Exception) {
                LocalDateTime.now().plusHours(1)
            }
        }
    }

    private fun parsePointCondition(value: String): PointCondition {
        return PointCondition.entries.firstOrNull { it.name == value.uppercase() } ?: PointCondition.MEDIUM
    }

    private fun parseSkillLevel(value: String): SkillLevel {
        return SkillLevel.entries.firstOrNull { it.name == value.uppercase() } ?: SkillLevel.BEGINNER
    }

    private fun parseEventStatus(value: String): EventStatus {
        return EventStatus.entries.firstOrNull { it.name == value.uppercase() } ?: EventStatus.PLANNED
    }

    private fun parseGroundType(value: String): GroundType {
        return GroundType.entries.firstOrNull { it.name == value.uppercase() } ?: GroundType.WORKOUT
    }

    private fun parseNoiseLevel(value: String): NoiseLevel {
        return NoiseLevel.entries.firstOrNull { it.name == value.uppercase() } ?: NoiseLevel.MEDIUM
    }

    private fun parseFriendRelationStatus(value: String): FriendRelationStatus {
        return FriendRelationStatus.entries.firstOrNull { it.name == value.uppercase() }
            ?: FriendRelationStatus.NONE
    }
}
