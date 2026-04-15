package com.example.myapplication.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.myapplication.data.model.Event
import com.example.myapplication.data.model.EventStatus
import com.example.myapplication.data.model.MapPoint
import com.example.myapplication.data.model.PointCondition

object AppState {
    var currentUserId by mutableStateOf("user_1")

    val events = mutableStateListOf<Event>().apply { addAll(MockData.initialEvents) }
    val joinedEventIds = mutableStateListOf<String>()

    fun addEvent(event: Event) = events.add(0, event)
    fun replaceEvents(newEvents: List<Event>) {
        val normalized = newEvents.map { event ->
            event.copy(currentParticipants = event.currentParticipants.distinct())
        }
        events.clear()
        events.addAll(normalized)
        joinedEventIds.clear()
        normalized.filter { currentUserId in it.currentParticipants }
            .mapTo(joinedEventIds) { it.id }
    }

    fun joinEvent(eventId: String) {
        val index = events.indexOfFirst { it.id == eventId }
        if (index == -1) return

        val event = events[index]
        if (currentUserId in event.currentParticipants) {
            if (eventId !in joinedEventIds) joinedEventIds.add(eventId)
            return
        }
        if (event.currentParticipants.size >= event.maxParticipants) return

        events[index] = event.copy(
            currentParticipants = (event.currentParticipants + currentUserId).distinct()
        )
        if (eventId !in joinedEventIds) joinedEventIds.add(eventId)
    }

    fun leaveEvent(eventId: String) {
        val index = events.indexOfFirst { it.id == eventId }
        if (index == -1) return

        val event = events[index]
        if (currentUserId in event.currentParticipants) {
            events[index] = event.copy(
                currentParticipants = event.currentParticipants.filterNot { it == currentUserId }
            )
        }
        joinedEventIds.remove(eventId)
    }

    fun isJoined(eventId: String): Boolean {
        val inRuntimeJoined = eventId in joinedEventIds
        val inParticipants = events.firstOrNull { it.id == eventId }
            ?.currentParticipants
            ?.contains(currentUserId) == true
        return inRuntimeJoined || inParticipants
    }

    fun eventsForGround(groundId: String): List<Event> =
        events.filter { it.groundId == groundId && it.status == EventStatus.PLANNED }

    var isDarkTheme by mutableStateOf(false)
    var notificationsEnabled by mutableStateOf(true)
    var notifyMinutesBefore by mutableStateOf(30)
    var mainTabIndex by mutableStateOf(0)
    var pendingJoinEventId by mutableStateOf<String?>(null)

    val mapPoints = mutableStateListOf<MapPoint>().apply {
        addAll(
            listOf(
                MapPoint(
                    id = "g1",
                    title = MockData.grounds[0].title,
                    address = MockData.grounds[0].address,
                    latitude = 52.9693,
                    longitude = 36.0930,
                    hasLighting = true,
                    condition = PointCondition.EXCELLENT,
                    isQuietTraining = false
                ),
                MapPoint(
                    id = "g2",
                    title = MockData.grounds[1].title,
                    address = MockData.grounds[1].address,
                    latitude = 52.9582,
                    longitude = 36.0728,
                    hasLighting = true,
                    condition = PointCondition.MEDIUM,
                    isQuietTraining = false
                ),
                MapPoint(
                    id = "g3",
                    title = MockData.grounds[2].title,
                    address = MockData.grounds[2].address,
                    latitude = 52.9738,
                    longitude = 36.0521,
                    hasLighting = false,
                    condition = PointCondition.MEDIUM,
                    isQuietTraining = false
                ),
                MapPoint(
                    id = "g4",
                    title = MockData.grounds[3].title,
                    address = MockData.grounds[3].address,
                    latitude = 52.9508,
                    longitude = 36.0412,
                    hasLighting = true,
                    condition = PointCondition.EXCELLENT,
                    isQuietTraining = true
                ),
                MapPoint(
                    id = "g5",
                    title = MockData.grounds[4].title,
                    address = MockData.grounds[4].address,
                    latitude = 52.9862,
                    longitude = 36.0766,
                    hasLighting = false,
                    condition = PointCondition.BAD,
                    isQuietTraining = false
                )
            )
        )
    }

    var mapPointScale by mutableStateOf(1.0f)

    fun addMapPoint(point: MapPoint) {
        mapPoints.add(0, point)
    }

    fun replaceMapPoints(points: List<MapPoint>) {
        mapPoints.clear()
        mapPoints.addAll(points)
    }
}
