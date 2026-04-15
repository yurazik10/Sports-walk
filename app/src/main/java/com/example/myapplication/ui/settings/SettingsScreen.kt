package com.example.myapplication.ui.settings

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.AppState
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.remote.ImageUploadUtil
import com.example.myapplication.data.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val authPrefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)
    val setPrefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(authPrefs.getString("name", "") ?: "") }
    var email by remember { mutableStateOf(authPrefs.getString("email", "") ?: "") }
    var avatarUri by remember {
        mutableStateOf(
            authPrefs.getString("avatar_uri", "")?.takeIf { it.isNotBlank() }
                ?: (authPrefs.getString("avatar_url", "") ?: "")
        )
    }
    var saved by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf("") }
    var profileSaving by remember { mutableStateOf(false) }
    var avatarUploading by remember { mutableStateOf(false) }

    var darkTheme by remember { mutableStateOf(AppState.isDarkTheme) }
    var notifEnabled by remember { mutableStateOf(AppState.notificationsEnabled) }
    var notifMinutes by remember { mutableStateOf(AppState.notifyMinutesBefore) }
    var pointScale by remember { mutableStateOf(AppState.mapPointScale) }

    var avatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(Unit) {
        when (val result = AuthRepository.refreshProfile(context)) {
            is BackendResult.Success -> {
                name = result.data.name
                email = result.data.email
                val remoteAvatar = result.data.avatarUrl.orEmpty()
                if (remoteAvatar.isNotBlank()) {
                    avatarUri = remoteAvatar
                    authPrefs.edit()
                        .putString("avatar_url", remoteAvatar)
                        .putString("avatar_uri", remoteAvatar)
                        .putString("name", result.data.name)
                        .putString("email", result.data.email)
                        .putString("city", result.data.city.orEmpty())
                        .apply()
                }
            }
            is BackendResult.Error -> Unit
        }
    }

    LaunchedEffect(avatarUri) {
        avatarBitmap = loadAvatarBitmap(context, avatarUri)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            avatarUri = it.toString()
            authPrefs.edit().putString("avatar_uri", avatarUri).apply()
            saved = false
            profileError = ""

            scope.launch {
                avatarUploading = true
                val avatarBase64 = ImageUploadUtil.uriToBase64(context, avatarUri)
                if (avatarBase64 == null) {
                    profileError = "Не удалось подготовить изображение аватара"
                    avatarUploading = false
                    return@launch
                }
                when (val result = AuthRepository.updateProfile(context, avatarBase64 = avatarBase64)) {
                    is BackendResult.Success -> {
                        authPrefs.edit()
                            .putString("name", result.data.name)
                            .putString("email", result.data.email)
                            .putString("city", result.data.city.orEmpty())
                            .putString("avatar_url", result.data.avatarUrl.orEmpty())
                            .putString("avatar_uri", result.data.avatarUrl ?: avatarUri)
                            .apply()
                        avatarUri = result.data.avatarUrl ?: avatarUri
                        profileError = ""
                        saved = true
                    }
                    is BackendResult.Error -> {
                        profileError = result.message
                    }
                }
                avatarUploading = false
            }
        }
    }

    val profileValid = isProfileValid(name, email)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsSectionLabel("Внешний вид")
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Тёмная тема", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (darkTheme) "Включена" else "Выключена",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = darkTheme,
                        onCheckedChange = { value ->
                            darkTheme = value
                            AppState.isDarkTheme = value
                            setPrefs.edit().putBoolean("dark_theme", value).apply()
                        }
                    )
                }
            }

            SettingsSectionLabel("Профиль")
            SettingsCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable { imagePicker.launch("image/*") },
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarBitmap != null) {
                                    Image(
                                        bitmap = avatarBitmap!!,
                                        contentDescription = "Аватар",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        text = name.firstOrNull()?.uppercase() ?: "?",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "Изменить фото",
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        Column {
                            Text("Фото профиля", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("Нажмите для выбора", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            saved = false
                            profileError = ""
                        },
                        label = { Text("Логин") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            saved = false
                            profileError = ""
                        },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )

                    if (profileError.isNotEmpty()) {
                        Text(profileError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            if (!profileValid) {
                                profileError = "Проверьте логин и email"
                                return@Button
                            }
                            scope.launch {
                                profileSaving = true
                                profileError = ""
                                when (
                                    val result = AuthRepository.updateProfile(
                                        context = context,
                                        name = name.trim()
                                    )
                                ) {
                                    is BackendResult.Success -> {
                                        authPrefs.edit()
                                            .putString("name", result.data.name)
                                            .putString("email", email.trim())
                                            .putString("city", result.data.city.orEmpty())
                                            .putString("avatar_url", result.data.avatarUrl.orEmpty())
                                            .putString("avatar_uri", result.data.avatarUrl ?: avatarUri)
                                            .apply()
                                        name = result.data.name
                                        avatarUri = result.data.avatarUrl ?: avatarUri
                                        saved = true
                                    }
                                    is BackendResult.Error -> {
                                        profileError = result.message
                                    }
                                }
                                profileSaving = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        enabled = profileValid && !profileSaving && !avatarUploading
                    ) {
                        if (profileSaving || avatarUploading) {
                            Text("Сохранение...")
                        } else if (saved) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Сохранено")
                        } else {
                            Text("Сохранить изменения")
                        }
                    }
                }
            }

            SettingsSectionLabel("Уведомления")
            SettingsCard {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Push-уведомления", style = MaterialTheme.typography.bodyLarge)
                            Text("О предстоящих сборах", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = notifEnabled,
                            onCheckedChange = { value ->
                                notifEnabled = value
                                AppState.notificationsEnabled = value
                                setPrefs.edit().putBoolean("notifications_on", value).apply()
                            }
                        )
                    }

                    if (notifEnabled) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15 to "15 мин", 30 to "30 мин", 60 to "1 час").forEach { (minutes, label) ->
                                FilterChip(
                                    selected = notifMinutes == minutes,
                                    onClick = {
                                        notifMinutes = minutes
                                        AppState.notifyMinutesBefore = minutes
                                        setPrefs.edit().putInt("notify_minutes", minutes).apply()
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            SettingsSectionLabel("Карта")
            SettingsCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Размер точек на карте", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        when {
                            pointScale < 0.9f -> "Маленькие"
                            pointScale > 1.3f -> "Крупные"
                            else -> "Средние"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = pointScale,
                        onValueChange = { value ->
                            pointScale = value
                            AppState.mapPointScale = value
                            setPrefs.edit().putFloat("map_point_scale", value).apply()
                        },
                        valueRange = 0.7f..2.0f
                    )
                    Text(
                        text = "Текущее значение: ${(pointScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun isProfileValid(name: String, email: String): Boolean {
    val login = name.trim()
    val mail = email.trim()
    if (login.isBlank() || isZeroValue(login)) return false
    if (mail.isBlank() || isZeroValue(mail)) return false
    return Patterns.EMAIL_ADDRESS.matcher(mail).matches()
}

private fun isZeroValue(value: String): Boolean = value.all { it == '0' }

private suspend fun loadAvatarBitmap(context: Context, avatarRef: String): ImageBitmap? {
    if (avatarRef.isBlank()) return null
    return withContext(Dispatchers.IO) {
        try {
            val bitmap = if (avatarRef.startsWith("http://") || avatarRef.startsWith("https://")) {
                URL(avatarRef).openStream().use { BitmapFactory.decodeStream(it) }
            } else {
                context.contentResolver.openInputStream(Uri.parse(avatarRef))?.use { BitmapFactory.decodeStream(it) }
            }
            bitmap?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        content()
    }
}
