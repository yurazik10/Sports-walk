@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myapplication.ui.profile

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.myapplication.R
import com.example.myapplication.data.AppState
import com.example.myapplication.data.MockData
import com.example.myapplication.data.model.EventStatus
import com.example.myapplication.data.model.VisitHistoryItem
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.repository.AuthRepository
import com.example.myapplication.data.repository.CommunityRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ProfileTab { PROFILE, HISTORY }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)

    var name by remember { mutableStateOf(prefs.getString("name", MockData.currentUser.name) ?: MockData.currentUser.name) }
    var email by remember { mutableStateOf(prefs.getString("email", "") ?: "") }
    var avatarUri by remember {
        mutableStateOf(
            prefs.getString("avatar_uri", "")?.takeIf { it.isNotBlank() }
                ?: prefs.getString("avatar_url", "").orEmpty()
        )
    }
    var avatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var empathy by remember { mutableStateOf(prefs.getInt("empathy_points", MockData.currentUser.empathyScore)) }
    var reliabilityRaw by remember { mutableStateOf(prefs.getInt("rating", prefs.getInt("reliability_points", 100))) }
    var entries by remember { mutableStateOf(prefs.getInt("total_entries", MockData.currentUser.totalEvents)) }
    var visited by remember { mutableStateOf(prefs.getInt("total_visited", 0)) }

    var activeTab by remember { mutableStateOf(ProfileTab.PROFILE) }
    var history by remember { mutableStateOf<List<VisitHistoryItem>>(emptyList()) }
    var historyError by remember { mutableStateOf("") }
    var historyLoading by remember { mutableStateOf(false) }
    var selectedReview by remember { mutableStateOf<VisitHistoryItem?>(null) }
    var submitError by remember { mutableStateOf("") }
    var submitLoading by remember { mutableStateOf(false) }
    var logoutError by remember { mutableStateOf("") }
    var logoutLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        when (val refreshed = AuthRepository.refreshProfile(context)) {
            is BackendResult.Success -> {
                name = refreshed.data.name
                email = refreshed.data.email
                avatarUri = refreshed.data.avatarUrl.orEmpty().ifBlank { avatarUri }
                empathy = refreshed.data.empathyPoints
                reliabilityRaw = refreshed.data.rating ?: refreshed.data.reliabilityPoints
                entries = refreshed.data.totalEntries
                visited = refreshed.data.totalVisited
            }
            is BackendResult.Error -> {
                name = prefs.getString("name", name) ?: name
                email = prefs.getString("email", email) ?: email
                avatarUri = prefs.getString("avatar_uri", avatarUri).orEmpty()
                empathy = prefs.getInt("empathy_points", empathy)
                reliabilityRaw = prefs.getInt("rating", prefs.getInt("reliability_points", reliabilityRaw))
                entries = prefs.getInt("total_entries", entries)
                visited = prefs.getInt("total_visited", visited)
            }
        }

        historyLoading = true
        when (val result = CommunityRepository.getVisitHistory(context)) {
            is BackendResult.Success -> {
                history = result.data
                historyError = ""
            }
            is BackendResult.Error -> historyError = result.message
        }
        historyLoading = false
    }

    LaunchedEffect(avatarUri) {
        avatarBitmap = loadProfileAvatarBitmap(context, avatarUri)
    }

    val myEvents = AppState.events.filter { it.creatorUid == AppState.currentUserId || AppState.isJoined(it.id) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (AppState.isDarkTheme) {
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        } else {
            Image(
                painter = painterResource(id = R.drawable.bg_profile_curves),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp)
        ) {
            item {
                TopAppBar(
                    title = { Text("Профиль", fontWeight = FontWeight.SemiBold) },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Настройки")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap!!,
                                contentDescription = "Аватар",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                (name.firstOrNull()?.uppercase() ?: "?"),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (email.isNotBlank()) Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    OutlinedButton(
                        onClick = {
                            if (logoutLoading) return@OutlinedButton
                            logoutLoading = true
                            logoutError = ""
                            scope.launch {
                                when (val result = AuthRepository.logout(context)) {
                                    is BackendResult.Success -> onLogout()
                                    is BackendResult.Error -> logoutError = result.message
                                }
                                logoutLoading = false
                            }
                        },
                        enabled = !logoutLoading,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                    ) { Text("Выйти", color = MaterialTheme.colorScheme.error) }
                    if (logoutError.isNotBlank()) Text(logoutError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(Modifier.weight(1f), "Эмпатия", empathy.toString())
                    StatCard(Modifier.weight(1f), "Надёжность", "%.1f".format(Locale.US, rawRatingToStars(reliabilityRaw)))
                    StatCard(Modifier.weight(1f), "Посещено", visited.toString())
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = activeTab == ProfileTab.PROFILE, onClick = { activeTab = ProfileTab.PROFILE }, label = { Text("Профиль") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = activeTab == ProfileTab.HISTORY, onClick = { activeTab = ProfileTab.HISTORY }, label = { Text("История посещений") }, modifier = Modifier.weight(1f))
                }
            }

            if (activeTab == ProfileTab.PROFILE) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Записей на сборы: $entries")
                            Text("Фактически посещено: $visited")
                        }
                    }
                }
                items(myEvents.take(8), key = { it.id }) { event ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(event.groundTitle, fontWeight = FontWeight.Medium)
                                Text("${event.currentParticipants.size}/${event.maxParticipants}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(event.status.label, color = when (event.status) {
                                EventStatus.PLANNED -> MaterialTheme.colorScheme.primary
                                EventStatus.COMPLETED -> MaterialTheme.colorScheme.secondary
                                EventStatus.CANCELLED -> MaterialTheme.colorScheme.error
                            })
                        }
                    }
                }
            } else {
                if (historyLoading) {
                    item { Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                } else if (historyError.isNotBlank()) {
                    item { Text(historyError, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
                } else if (history.isEmpty()) {
                    item { Text("История пока пустая", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(history, key = { it.eventId }) { item ->
                        HistoryItem(item, onReview = { selectedReview = item })
                    }
                }
            }
        }
    }

    selectedReview?.let { event ->
        ReviewDialog(
            event = event,
            loading = submitLoading,
            externalError = submitError,
            onDismiss = { if (!submitLoading) selectedReview = null },
            onSubmit = { comment, photo, lat, lng, l, c, n, discomfort, feedback ->
                submitLoading = true
                submitError = ""
                scope.launch {
                    when (val result = CommunityRepository.submitVisitReview(context, event.eventId, event.mapPointId, comment, photo, lat, lng, l, c, n, feedback, discomfort)) {
                        is BackendResult.Success -> {
                            selectedReview = null
                            when (val refreshed = CommunityRepository.getVisitHistory(context)) {
                                is BackendResult.Success -> history = refreshed.data
                                is BackendResult.Error -> historyError = refreshed.message
                            }
                        }
                        is BackendResult.Error -> submitError = result.message
                    }
                    submitLoading = false
                }
            }
        )
    }
}

@Composable
private fun HistoryItem(item: VisitHistoryItem, onReview: () -> Unit) {
    val formatter = remember { DateTimeFormatter.ofPattern("d MMM HH:mm", Locale("ru")) }
    val canReview = !item.hasReview && LocalDateTime.now().isBefore(item.reviewDeadline)
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.groundTitle, fontWeight = FontWeight.SemiBold)
            Text(item.groundAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${item.startTime.format(formatter)} - ${item.endTime.format(DateTimeFormatter.ofPattern("HH:mm"))}", style = MaterialTheme.typography.bodySmall)
            when {
                item.hasReview -> Text("Отзыв отправлен", color = MaterialTheme.colorScheme.primary)
                canReview -> Button(onClick = onReview, modifier = Modifier.fillMaxWidth()) { Text("Оставить отзыв") }
                else -> Text("Окно отзыва закрыто", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ReviewDialog(
    event: VisitHistoryItem,
    loading: Boolean,
    externalError: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String?, Double?, Double?, Int, Int, Int, Boolean, Map<String, Map<String, Boolean>>) -> Unit
) {
    val context = LocalContext.current
    var comment by remember(event.eventId) { mutableStateOf("") }
    var photo by remember(event.eventId) { mutableStateOf<String?>(null) }
    var lat by remember(event.eventId) { mutableStateOf<Double?>(null) }
    var lng by remember(event.eventId) { mutableStateOf<Double?>(null) }
    var discomfort by remember(event.eventId) { mutableStateOf(false) }
    var lRating by remember(event.eventId) { mutableStateOf(4f) }
    var cRating by remember(event.eventId) { mutableStateOf(4f) }
    var nRating by remember(event.eventId) { mutableStateOf(4f) }
    var localError by remember(event.eventId) { mutableStateOf("") }
    val myId = AppState.currentUserId
    val present = remember(event.eventId) { mutableStateMapOf<String, Boolean>() }
    val helpful = remember(event.eventId) { mutableStateMapOf<String, Boolean>() }
    val polite = remember(event.eventId) { mutableStateMapOf<String, Boolean>() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> photo = uri?.toString() }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            localError = "Нет доступа к геолокации"
            return@rememberLauncherForActivityResult
        }
        val point = getLastLocation(context)
        if (point != null) {
            lat = point.latitude
            lng = point.longitude
            localError = ""
        } else localError = "Не удалось получить координаты"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Отзыв о тренировке") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = comment, onValueChange = { comment = it; localError = "" }, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth(), enabled = !loading)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { photoPicker.launch("image/*") }, enabled = !loading, modifier = Modifier.weight(1f)) { Text(if (photo == null) "Фото" else "Фото готово") }
                    OutlinedButton(onClick = {
                        if (hasLocationPermission(context)) {
                            val p = getLastLocation(context)
                            if (p != null) { lat = p.latitude; lng = p.longitude } else localError = "Не удалось получить координаты"
                        } else permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }, enabled = !loading, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.MyLocation, contentDescription = null)
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(if (lat == null) "Чек-ин" else "Чек-ин готов")
                    }
                }
                Text("Освещение: ${lRating.toInt()}"); Slider(value = lRating, onValueChange = { lRating = it }, valueRange = 1f..5f, steps = 3)
                Text("Состояние: ${cRating.toInt()}"); Slider(value = cRating, onValueChange = { cRating = it }, valueRange = 1f..5f, steps = 3)
                Text("Шум/людность: ${nRating.toInt()}"); Slider(value = nRating, onValueChange = { nRating = it }, valueRange = 1f..5f, steps = 3)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Чувствовал дискомфорт")
                    Switch(checked = discomfort, onCheckedChange = { discomfort = it }, enabled = !loading)
                }
                event.participants.filter { it.userId != myId }.forEach { p ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(p.userName, modifier = Modifier.weight(1f))
                        FilterChip(selected = present[p.userId] == true, onClick = { present[p.userId] = !(present[p.userId] == true) }, label = { Text("Был") })
                        FilterChip(selected = helpful[p.userId] == true, onClick = { helpful[p.userId] = !(helpful[p.userId] == true) }, label = { Text("Помогал") })
                        FilterChip(selected = polite[p.userId] == true, onClick = { polite[p.userId] = !(polite[p.userId] == true) }, label = { Text("Вежлив") })
                    }
                }
                val error = if (localError.isNotBlank()) localError else externalError
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val text = comment.trim()
                if (text.isBlank()) {
                    localError = "Комментарий обязателен"
                    return@Button
                }
                if (photo.isNullOrBlank() && (lat == null || lng == null)) {
                    localError = "Нужен чек-ин или фото"
                    return@Button
                }
                val feedback = mutableMapOf<String, Map<String, Boolean>>()
                event.participants.filter { it.userId != myId }.forEach { p ->
                    feedback[p.userId] = mapOf(
                        "was_present" to (present[p.userId] == true),
                        "helpful" to (helpful[p.userId] == true),
                        "polite" to (polite[p.userId] == true)
                    )
                }
                onSubmit(text, photo, lat, lng, lRating.toInt(), cRating.toInt(), nRating.toInt(), discomfort, feedback)
            }, enabled = !loading) {
                if (loading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp) else Text("Отправить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Отмена") } }
    )
}

@Composable
private fun StatCard(modifier: Modifier, title: String, value: String) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private suspend fun loadProfileAvatarBitmap(context: Context, avatarRef: String): ImageBitmap? {
    if (avatarRef.isBlank()) return null
    return withContext(Dispatchers.IO) {
        try {
            val bitmap = if (avatarRef.startsWith("http://") || avatarRef.startsWith("https://")) {
                URL(avatarRef).openStream().use { BitmapFactory.decodeStream(it) }
            } else {
                context.contentResolver.openInputStream(Uri.parse(avatarRef))
                    ?.use { BitmapFactory.decodeStream(it) }
            }
            bitmap?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

private fun getLastLocation(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }
}

private fun rawRatingToStars(raw: Int): Float {
    return if (raw > 5) {
        raw.coerceIn(0, 100) / 20f
    } else {
        raw.coerceIn(0, 5).toFloat()
    }
}
