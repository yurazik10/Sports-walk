package com.example.myapplication.ui.events

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.AppState
import com.example.myapplication.data.model.Event
import com.example.myapplication.data.model.EventStatus
import com.example.myapplication.data.model.GroundType
import com.example.myapplication.data.model.NoiseLevel
import com.example.myapplication.data.model.SkillLevel
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.repository.CommunityRepository
import com.example.myapplication.notifications.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventsScreen(
    onCreateEvent: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var filterToday by remember { mutableStateOf(false) }
    var filterQuiet by remember { mutableStateOf(false) }
    var filterFriendsOnly by remember { mutableStateOf(false) }
    var filterSkill by remember { mutableStateOf<SkillLevel?>(null) }
    var filterActivity by remember { mutableStateOf<GroundType?>(null) }
    var filterNoise by remember { mutableStateOf<NoiseLevel?>(null) }
    var filterLighting by remember { mutableStateOf<Boolean?>(null) }
    var filterBench by remember { mutableStateOf<Boolean?>(null) }
    var filterChangingRoom by remember { mutableStateOf<Boolean?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showJoinByLinkDialog by remember { mutableStateOf(false) }
    var joinLinkValue by remember { mutableStateOf("") }
    var joinLinkLoading by remember { mutableStateOf(false) }
    var joinLinkError by remember { mutableStateOf("") }
    var selectedEvent by remember { mutableStateOf<Event?>(null) }
    var actionError by remember { mutableStateOf("") }
    var actionInfo by remember { mutableStateOf("") }
    var friendIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeFilterCount = listOf(
        filterToday,
        filterQuiet,
        filterFriendsOnly,
        filterSkill != null,
        filterActivity != null,
        filterNoise != null,
        filterLighting != null,
        filterBench != null,
        filterChangingRoom != null
    ).count { it }

    val mapPointById = AppState.mapPoints.associateBy { it.id }

    suspend fun joinEventById(eventId: String, fromLink: Boolean = false) {
        when (val result = CommunityRepository.joinEvent(context, eventId)) {
            is BackendResult.Success -> {
                val joinedEvent = AppState.events.firstOrNull { it.id == eventId }
                if (joinedEvent != null && AppState.notificationsEnabled) {
                    NotificationHelper.scheduleReminder(context, joinedEvent, AppState.notifyMinutesBefore)
                }
                actionError = ""
                actionInfo = if (fromLink) "Вы присоединились к сбору по ссылке" else "Вы присоединились к сбору"
            }
            is BackendResult.Error -> {
                actionInfo = ""
                actionError = result.message
            }
        }
    }

    LaunchedEffect(Unit) {
        CommunityRepository.syncAll(context)
        when (val friendsResult = CommunityRepository.getFriendsState(context)) {
            is BackendResult.Success -> {
                friendIds = friendsResult.data.friends.map { it.id }.toSet()
            }
            is BackendResult.Error -> Unit
        }
    }

    LaunchedEffect(AppState.pendingJoinEventId) {
        val pending = AppState.pendingJoinEventId?.trim().orEmpty()
        if (pending.isBlank()) return@LaunchedEffect
        AppState.pendingJoinEventId = null
        joinLinkLoading = true
        joinLinkError = ""
        joinEventById(pending, fromLink = true)
        joinLinkLoading = false
    }

    val filtered = AppState.events.filter { e ->
        val point = mapPointById[e.groundId]
        val hasPointFilters =
            filterActivity != null ||
                filterNoise != null ||
                filterLighting != null ||
                filterBench != null ||
                filterChangingRoom != null

        val pointMatches = if (point == null) {
            !hasPointFilters
        } else {
            (filterActivity == null || point.category == filterActivity) &&
                (filterNoise == null || point.noiseLevel == filterNoise) &&
                (filterLighting == null || point.hasLighting == filterLighting) &&
                (filterBench == null || point.hasBench == filterBench) &&
                (filterChangingRoom == null || point.hasChangingRoom == filterChangingRoom)
        }

        e.status == EventStatus.PLANNED &&
            (!filterToday || e.startTime.toLocalDate() == LocalDate.now()) &&
            (!filterQuiet || e.isQuiet) &&
            (!filterFriendsOnly || e.creatorUid in friendIds) &&
            (filterSkill == null || e.skillLevel == filterSkill) &&
            pointMatches
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Фильтры сборов", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = {
                        filterToday = false
                        filterQuiet = false
                        filterFriendsOnly = false
                        filterSkill = null
                        filterActivity = null
                        filterNoise = null
                        filterLighting = null
                        filterBench = null
                        filterChangingRoom = null
                    }) {
                        Text("Сбросить всё")
                    }
                }
                Text(
                    text = if (activeFilterCount == 0) "Фильтры не выбраны" else "Активно фильтров: $activeFilterCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilterSection(title = "Время и формат") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = filterToday, onClick = { filterToday = !filterToday }, label = { Text("Сегодня") })
                        FilterChip(selected = !filterToday, onClick = { filterToday = false }, label = { Text("Все дни") })
                        FilterChip(selected = filterQuiet, onClick = { filterQuiet = !filterQuiet }, label = { Text("Тихий сбор") })
                        FilterChip(
                            selected = filterFriendsOnly,
                            onClick = { filterFriendsOnly = !filterFriendsOnly },
                            label = { Text("Сборы друзей") }
                        )
                    }
                }

                FilterSection(title = "Уровень подготовки") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = filterSkill == null, onClick = { filterSkill = null }, label = { Text("Любой") })
                        SkillLevel.entries.forEach { level ->
                            FilterChip(
                                selected = filterSkill == level,
                                onClick = { filterSkill = if (filterSkill == level) null else level },
                                label = { Text(level.label) }
                            )
                        }
                    }
                }

                FilterSection(title = "Тип активности") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = filterActivity == null, onClick = { filterActivity = null }, label = { Text("Любой") })
                        GroundType.entries.forEach { type ->
                            FilterChip(
                                selected = filterActivity == type,
                                onClick = { filterActivity = if (filterActivity == type) null else type },
                                label = { Text(type.label) }
                            )
                        }
                    }
                }

                FilterSection(title = "Шум и освещение") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = filterNoise == null, onClick = { filterNoise = null }, label = { Text("Шум: любой") })
                        NoiseLevel.entries.forEach { level ->
                            FilterChip(
                                selected = filterNoise == level,
                                onClick = { filterNoise = if (filterNoise == level) null else level },
                                label = { Text(level.label) }
                            )
                        }
                        FilterChip(selected = filterLighting == null, onClick = { filterLighting = null }, label = { Text("Свет: любой") })
                        FilterChip(selected = filterLighting == true, onClick = { filterLighting = true }, label = { Text("Освещено") })
                        FilterChip(selected = filterLighting == false, onClick = { filterLighting = false }, label = { Text("Не освещено") })
                    }
                }

                FilterSection(title = "Инфраструктура") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = filterBench == null, onClick = { filterBench = null }, label = { Text("Скамейки: любые") })
                        FilterChip(selected = filterBench == true, onClick = { filterBench = true }, label = { Text("Со скамейками") })
                        FilterChip(selected = filterChangingRoom == null, onClick = { filterChangingRoom = null }, label = { Text("Раздевалки: любые") })
                        FilterChip(selected = filterChangingRoom == true, onClick = { filterChangingRoom = true }, label = { Text("С раздевалками") })
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { scope.launch { sheetState.hide(); showSheet = false } },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Закрыть")
                    }
                    Button(
                        onClick = { scope.launch { sheetState.hide(); showSheet = false } },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Применить")
                    }
                }
            }
        }
    }

    if (showJoinByLinkDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!joinLinkLoading) {
                    showJoinByLinkDialog = false
                }
            },
            title = { Text("Присоединиться по ссылке") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = joinLinkValue,
                        onValueChange = {
                            joinLinkValue = it
                            joinLinkError = ""
                        },
                        label = { Text("Ссылка или ID сбора") },
                        singleLine = true,
                        enabled = !joinLinkLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (joinLinkError.isNotBlank()) {
                        Text(
                            text = joinLinkError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !joinLinkLoading,
                    onClick = {
                        val eventId = parseEventIdFromJoinLink(joinLinkValue)
                        if (eventId == null) {
                            joinLinkError = "Ссылка некорректна"
                            return@Button
                        }
                        scope.launch {
                            joinLinkLoading = true
                            joinLinkError = ""
                            joinEventById(eventId, fromLink = true)
                            if (actionError.isBlank()) {
                                showJoinByLinkDialog = false
                                joinLinkValue = ""
                            } else {
                                joinLinkError = actionError
                            }
                            joinLinkLoading = false
                        }
                    }
                ) {
                    if (joinLinkLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Присоединиться")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !joinLinkLoading,
                    onClick = { showJoinByLinkDialog = false }
                ) {
                    Text("Отмена")
                }
            }
        )
    }

    selectedEvent?.let { event ->
        AlertDialog(
            onDismissRequest = { selectedEvent = null },
            title = { Text(event.groundTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Место: ${event.groundAddress}")
                    Text("Время: ${formatEventTime(event)}")
                    Text("Длительность: ${event.durationMinutes} мин")
                    Text("Уровень: ${event.skillLevel.label}")
                    Text("Активность: ${event.activityType.label}")
                    Text("Участники: ${event.currentParticipants.size}/${event.maxParticipants}")
                    Text("Формат: ${if (event.isQuiet) "Тихий" else "Обычный"}")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedEvent = null }) {
                    Text("Закрыть")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Сборы", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = { showJoinByLinkDialog = true }) {
                        Text("По ссылке")
                    }
                    BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                        IconButton(onClick = { showSheet = true }) {
                            Icon(Icons.Outlined.FilterList, contentDescription = "Фильтры")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateEvent,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(bottom = bottomPadding.calculateBottomPadding())
            ) {
                Icon(Icons.Default.Add, contentDescription = "Создать сбор")
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (actionInfo.isNotBlank()) {
                Text(
                    text = actionInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            if (actionError.isNotBlank()) {
                Text(
                    text = actionError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (filtered.isEmpty()) "Сборов пока нет" else "Найдено сборов: ${filtered.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeFilterCount > 0) {
                    AssistChip(
                        onClick = { showSheet = true },
                        label = { Text("$activeFilterCount фильтр(ов)") },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterToday,
                    onClick = { filterToday = !filterToday },
                    label = { Text("Сегодня") }
                )
                FilterChip(
                    selected = filterQuiet,
                    onClick = { filterQuiet = !filterQuiet },
                    label = { Text("Тихие") }
                )
                FilterChip(
                    selected = filterFriendsOnly,
                    onClick = { filterFriendsOnly = !filterFriendsOnly },
                    label = { Text("Друзья") }
                )
                if (filterToday || filterQuiet || filterFriendsOnly) {
                    TextButton(
                        onClick = {
                            filterToday = false
                            filterQuiet = false
                            filterFriendsOnly = false
                        }
                    ) {
                        Text("Сброс")
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomPadding.calculateBottomPadding() + 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillParentMaxHeight(0.6f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Подходящих сборов нет", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = onCreateEvent) { Text("Создать первый") }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { event ->
                        EventCard(
                            event = event,
                            isHost = event.creatorUid == AppState.currentUserId,
                            onOpenDetails = { selectedEvent = event },
                            onJoin = {
                                scope.launch {
                                    joinEventById(event.id)
                                }
                            },
                            onLeave = {
                                scope.launch {
                                    when (val result = CommunityRepository.leaveEvent(context, event.id)) {
                                        is BackendResult.Success -> {
                                            actionError = ""
                                            actionInfo = "Вы отменили участие"
                                            NotificationHelper.cancelReminder(context, event.id)
                                        }
                                        is BackendResult.Error -> actionError = result.message
                                    }
                                }
                            },
                            onShareLink = {
                                val inviteLink = buildEventInviteLink(event.id)
                                val shareText = "Присоединяйся к сбору:\n$inviteLink"
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Отправить ссылку"))
                                }.onFailure {
                                    actionInfo = ""
                                    actionError = "Не удалось открыть меню отправки"
                                }
                            },
                            onDelete = {
                                scope.launch {
                                    when (val result = CommunityRepository.deleteEvent(context, event.id)) {
                                        is BackendResult.Success -> actionError = ""
                                        is BackendResult.Error -> actionError = result.message
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            content()
        }
    }
}

@Composable
private fun EventCard(
    event: Event,
    isHost: Boolean,
    onOpenDetails: () -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onShareLink: () -> Unit,
    onDelete: () -> Unit
) {
    val isJoined = AppState.isJoined(event.id)
    val participantCount = event.currentParticipants.size
    val isFull = participantCount >= event.maxParticipants
    val isToday = event.startTime.toLocalDate() == LocalDate.now()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(
            1.dp,
            if (isJoined) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.groundTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.clickable { onOpenDetails() }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(event.groundAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (event.isQuiet) {
                        AssistChip(
                            onClick = {},
                            label = { Text("Тихий") },
                            modifier = Modifier.height(28.dp),
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = onShareLink) {
                            Text("Ссылка")
                        }
                        TextButton(onClick = onOpenDetails) {
                            Text("Подробнее")
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SuggestionChip(
                    onClick = {},
                    label = { Text(formatEventTime(event), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(28.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                SuggestionChip(
                    onClick = {},
                    label = { Text("${event.durationMinutes} мин", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(28.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                if (isToday) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Сегодня") },
                        modifier = Modifier.height(28.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            labelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    )
                }
            }

            if (isJoined && isToday) {
                Spacer(Modifier.height(6.dp))
                CountdownText(targetTime = event.startTime)
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SuggestionChip(
                    onClick = {},
                    label = { Text(event.skillLevel.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(28.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                SuggestionChip(
                    onClick = {},
                    label = { Text(event.activityType.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(28.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (isFull) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "$participantCount/${event.maxParticipants}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFull) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            when {
                isHost -> OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                ) { Text("Удалить сбор", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error) }

                isJoined -> OutlinedButton(
                    onClick = onLeave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) { Text("Вы записаны (отменить)", style = MaterialTheme.typography.labelMedium) }

                isFull -> OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                ) { Text("Мест нет", style = MaterialTheme.typography.labelMedium) }

                else -> Button(
                    onClick = onJoin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) { Text("Присоединиться", style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

@Composable
private fun CountdownText(targetTime: LocalDateTime) {
    var text by remember { mutableStateOf(remaining(targetTime)) }
    LaunchedEffect(targetTime) {
        while (true) {
            delay(30_000)
            text = remaining(targetTime)
        }
    }
    Text(
        "До старта: $text",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Medium
    )
}

private fun remaining(target: LocalDateTime): String {
    val d = Duration.between(LocalDateTime.now(), target)
    return when {
        d.isNegative -> "Идёт сейчас"
        d.toHours() > 0 -> "через ${d.toHours()} ч ${d.toMinutes() % 60} мин"
        d.toMinutes() > 0 -> "через ${d.toMinutes()} мин"
        else -> "прямо сейчас"
    }
}

private fun formatEventTime(event: Event): String {
    val today = LocalDate.now()
    val fmt = DateTimeFormatter.ofPattern("HH:mm")
    return when (event.startTime.toLocalDate()) {
        today -> "Сегодня в ${event.startTime.format(fmt)}"
        today.plusDays(1) -> "Завтра в ${event.startTime.format(fmt)}"
        else -> event.startTime.format(DateTimeFormatter.ofPattern("d MMM 'в' HH:mm", Locale("ru")))
    }
}

private fun buildEventInviteLink(eventId: String): String {
    return "ru.katushka.traintogether://event/join?eventId=$eventId"
}

private fun parseEventIdFromJoinLink(value: String): String? {
    val raw = value.trim()
    if (raw.isBlank()) return null
    if (raw.matches(Regex("[A-Za-z0-9_-]{1,80}"))) return raw

    val uri = runCatching { Uri.parse(raw) }.getOrNull()
    if (uri != null) {
        val candidates = listOf(
            uri.getQueryParameter("eventId"),
            uri.getQueryParameter("event_id"),
            uri.getQueryParameter("id"),
            uri.pathSegments.lastOrNull(),
            if (uri.host.equals("event", ignoreCase = true)) uri.pathSegments.firstOrNull() else null
        )
        candidates.forEach { candidate ->
            val normalized = candidate?.trim().orEmpty()
            if (normalized.matches(Regex("[A-Za-z0-9_-]{1,80}"))) {
                return normalized
            }
        }
    }

    val regexMatch = Regex("(?:eventId|event_id|id)=([A-Za-z0-9_-]{1,80})")
        .find(raw)
        ?.groupValues
        ?.getOrNull(1)
    return regexMatch
}
