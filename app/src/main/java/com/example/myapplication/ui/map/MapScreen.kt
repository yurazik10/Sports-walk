package com.example.myapplication.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.myapplication.R
import com.example.myapplication.data.AppState
import com.example.myapplication.data.model.GroundType
import com.example.myapplication.data.model.MapPoint
import com.example.myapplication.data.model.NoiseLevel
import com.example.myapplication.data.model.PointCondition
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.repository.CommunityRepository
import com.yandex.mapkit.MapKitFactory
import com.yandex.mapkit.geometry.Circle
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.geometry.Polyline
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.IconStyle
import com.yandex.mapkit.map.MapObjectTapListener
import com.yandex.mapkit.mapview.MapView
import com.yandex.runtime.image.ImageProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class GroundStats(
    val trainingsCount: Int,
    val totalDurationMinutes: Int
)

private data class ExternalSportPlace(
    val id: String,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: GroundType,
    val hasLighting: Boolean? = null,
    val isQuietTraining: Boolean? = null
)

private data class CityOption(
    val name: String,
    val point: Point
)

private data class WeatherInfo(
    val temperatureC: Int,
    val description: String,
    val isCold: Boolean
)

private data class GeoBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double
) {
    fun cacheKey(zoom: Float): String {
        val precision = when {
            zoom >= 14f -> 3
            zoom >= 12f -> 2
            else -> 1
        }
        return listOf(
            south.formatRounded(precision),
            west.formatRounded(precision),
            north.formatRounded(precision),
            east.formatRounded(precision),
            zoom.toInt()
        ).joinToString("|")
    }
}

private val externalHttpClient by lazy { OkHttpClient() }
private val overpassEndpoints = listOf(
    "https://overpass-api.de/api/interpreter",
    "https://overpass.kumi.systems/api/interpreter",
    "https://lz4.overpass-api.de/api/interpreter"
)

private val ORYOL_CENTER = Point(52.967129, 36.069647)
private val DEFAULT_CITY = CityOption("Орёл", ORYOL_CENTER)
private val CITY_OPTIONS = listOf(
    DEFAULT_CITY,
    CityOption("Москва", Point(55.751244, 37.618423)),
    CityOption("Санкт-Петербург", Point(59.93428, 30.335099)),
    CityOption("Казань", Point(55.796391, 49.108891)),
    CityOption("Екатеринбург", Point(56.838926, 60.605703)),
    CityOption("Новосибирск", Point(55.030199, 82.92043)),
    CityOption("Краснодар", Point(45.03547, 38.975313)),
    CityOption("Сочи", Point(43.585525, 39.723062))
)
private const val REQUIRED_LOCATION_ACCURACY_METERS = 10f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    onCreateEvent: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mapPoints = AppState.mapPoints
    val inputTextStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPointId by remember { mutableStateOf<String?>(null) }
    val selectedPoint = mapPoints.firstOrNull { it.id == selectedPointId }
    var showPointDetailsDialog by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf("") }
    var myLocationPoint by remember { mutableStateOf<Point?>(null) }
    var myLocationAccuracyMeters by remember { mutableStateOf<Float?>(null) }
    var routeTargetPoint by remember { mutableStateOf<Point?>(null) }
    var centerAfterPermission by remember { mutableStateOf(false) }

    var showAddDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var selectedLat by remember { mutableStateOf<Double?>(null) }
    var selectedLng by remember { mutableStateOf<Double?>(null) }
    var newPhotoUri by remember { mutableStateOf<String?>(null) }
    var newHasLighting by remember { mutableStateOf(false) }
    var newCondition by remember { mutableStateOf(PointCondition.MEDIUM) }
    var newIsQuietTraining by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf(GroundType.WORKOUT) }
    var newNoiseLevel by remember { mutableStateOf(NoiseLevel.MEDIUM) }
    var newHasBench by remember { mutableStateOf(false) }
    var newHasChangingRoom by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf("") }
    var addLoading by remember { mutableStateOf(false) }
    var autoCentered by remember { mutableStateOf(false) }
    var pickingPointMode by remember { mutableStateOf(false) }
    var resolvingAddress by remember { mutableStateOf(false) }
    var cameraPosition by remember { mutableStateOf(CameraPosition(ORYOL_CENTER, 12.5f, 0f, 0f)) }
    var visibleBounds by remember { mutableStateOf<GeoBounds?>(null) }
    var externalPlaces by remember { mutableStateOf<List<ExternalSportPlace>>(emptyList()) }
    var externalLoading by remember { mutableStateOf(false) }
    var externalError by remember { mutableStateOf("") }
    var selectedExternalPlaceId by remember { mutableStateOf<String?>(null) }
    val selectedExternalPlace = externalPlaces.firstOrNull { it.id == selectedExternalPlaceId }
    val externalCache = remember { mutableMapOf<String, List<ExternalSportPlace>>() }
    var filterCategory by remember { mutableStateOf<GroundType?>(null) }
    var filterLighting by remember { mutableStateOf<Boolean?>(null) }
    var filterQuietOnly by remember { mutableStateOf(false) }
    var actionPanelExpanded by remember { mutableStateOf(false) }
    var selectedCity by remember { mutableStateOf(DEFAULT_CITY) }
    var showCityDialog by remember { mutableStateOf(false) }
    var weatherLoading by remember { mutableStateOf(false) }
    var weatherError by remember { mutableStateOf("") }
    var weatherInfo by remember { mutableStateOf<WeatherInfo?>(null) }

    val visibleLocalPlaces = applyLocalMapFilters(
        points = visibleSportPlaces(mapPoints, cameraPosition),
        category = filterCategory,
        lighting = filterLighting,
        quietOnly = filterQuietOnly
    )
    val visibleExternalPlaces = applyExternalMapFilters(
        points = externalPlaces,
        category = filterCategory,
        lighting = filterLighting,
        quietOnly = filterQuietOnly
    )
    val placesCount = visibleLocalPlaces.size + visibleExternalPlaces.size

    LaunchedEffect(Unit) {
        CommunityRepository.syncAll(context)
    }

    LaunchedEffect(visibleLocalPlaces, visibleExternalPlaces) {
        if (selectedPointId != null && visibleLocalPlaces.none { it.id == selectedPointId }) {
            selectedPointId = null
        }
        if (selectedExternalPlaceId != null && visibleExternalPlaces.none { it.id == selectedExternalPlaceId }) {
            selectedExternalPlaceId = null
        }
    }

    LaunchedEffect(visibleBounds, cameraPosition.zoom) {
        val bounds = visibleBounds ?: return@LaunchedEffect
        if (cameraPosition.zoom < 8.5f) {
            externalPlaces = emptyList()
            externalError = ""
            return@LaunchedEffect
        }
        delay(400)
        val key = bounds.cacheKey(cameraPosition.zoom)
        val cached = externalCache[key]
        if (cached != null) {
            externalPlaces = cached
            externalError = ""
            return@LaunchedEffect
        }

        externalLoading = true
        when (val result = loadExternalSportPlaces(bounds)) {
            is BackendResult.Success -> {
                val deduplicated = result.data.filter { external ->
                    mapPoints.none {
                        distanceMeters(it.latitude, it.longitude, external.latitude, external.longitude) < 40
                    }
                }
                externalCache[key] = deduplicated
                externalPlaces = deduplicated
                externalError = ""
            }
            is BackendResult.Error -> {
                externalError = result.message
            }
        }
        externalLoading = false
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        newPhotoUri = uri?.toString()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted =
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            autoCentered = false
        } else {
            centerAfterPermission = false
            locationMessage = "Нет доступа к геолокации"
        }
    }

    val markerTapListener = remember {
        MapObjectTapListener { mapObject, _ ->
            val id = mapObject.userData as? String ?: return@MapObjectTapListener false
            if (id.startsWith("ext:")) {
                val externalId = id.removePrefix("ext:")
                selectedExternalPlaceId = if (selectedExternalPlaceId == externalId) null else externalId
                selectedPointId = null
            } else {
                selectedPointId = if (selectedPointId == id) null else id
                selectedExternalPlaceId = null
            }
            true
        }
    }

    val mapView = remember {
        MapView(context).apply {
            mapWindow.map.move(CameraPosition(ORYOL_CENTER, 12.5f, 0f, 0f))
        }
    }

    LaunchedEffect(selectedCity) {
        autoCentered = true
        mapView.mapWindow.map.move(
            CameraPosition(selectedCity.point, 12.5f, 0f, 0f)
        )
    }

    LaunchedEffect(selectedCity) {
        weatherLoading = true
        weatherError = ""
        when (val result = loadWeatherForCity(selectedCity)) {
            is BackendResult.Success -> {
                weatherInfo = result.data
            }
            is BackendResult.Error -> {
                weatherInfo = null
                weatherError = result.message
            }
        }
        weatherLoading = false
    }

    val pickCurrentMapCenter = {
        val target = mapView.mapWindow.map.cameraPosition.target
        selectedLat = target.latitude
        selectedLng = target.longitude
        resolvingAddress = true
        pickingPointMode = false
        addError = ""
        scope.launch {
            newAddress = reverseGeocodeByPoint(context, target)
                ?: "Координаты: %.6f, %.6f".format(Locale.US, target.latitude, target.longitude)
            resolvingAddress = false
            showAddDialog = true
        }
    }

    selectedPoint?.let { point ->
        if (showPointDetailsDialog) {
            val stats = calculatePointStats(point.id)
            AlertDialog(
                onDismissRequest = { showPointDetailsDialog = false },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(point.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            point.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniInfoPill("Тренировок ${stats.trainingsCount}")
                            MiniInfoPill("Время ${formatHoursDetailed(stats.totalDurationMinutes)}")
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InfoLine("Безопасно вечером", if (point.hasLighting) "Да (освещено)" else "Нет")
                        InfoLine("Состояние площадки", point.condition.label)
                        InfoLine("Категория", point.category.label)
                        InfoLine("Шум/людность", point.noiseLevel.label)
                        InfoLine("Скамейки", if (point.hasBench) "Есть" else "Нет")
                        InfoLine("Раздевалки", if (point.hasChangingRoom) "Есть" else "Нет")
                        InfoLine("Тихая тренировка", if (point.isQuietTraining) "Да" else "Нет")
                        InfoLine("Неловкость (голосов)", point.discomfortVotes.toString())
                        InfoLine("Фото", if (point.photoUri.isNullOrBlank()) "Нет" else "Добавлено")
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showPointDetailsDialog = false
                            onCreateEvent()
                        }
                    ) {
                        Text("Создать тренировку")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showPointDetailsDialog = false
                        selectedPointId = null
                    }) {
                        Text("Назад к карте")
                    }
                }
            )
        }
    }

    selectedExternalPlace?.let { place ->
        if (showPointDetailsDialog) {
            AlertDialog(
                onDismissRequest = { showPointDetailsDialog = false },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(place.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            place.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniInfoPill("Внешняя карта")
                            MiniInfoPill(place.category.label)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InfoLine(
                            "Освещение",
                            when (place.hasLighting) {
                                true -> "Есть"
                                false -> "Нет"
                                null -> "Неизвестно"
                            }
                        )
                        InfoLine("Координаты", "%.6f, %.6f".format(Locale.US, place.latitude, place.longitude))
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            selectedLat = place.latitude
                            selectedLng = place.longitude
                            newTitle = place.title
                            newAddress = place.address
                            showPointDetailsDialog = false
                            showAddDialog = true
                        }
                    ) {
                        Text("Добавить в мои места")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showPointDetailsDialog = false
                        selectedExternalPlaceId = null
                    }) {
                        Text("Назад")
                    }
                }
            )
        }
    }

    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("Выбор города") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CITY_OPTIONS.forEach { city ->
                        TextButton(
                            onClick = {
                                selectedCity = city
                                selectedPointId = null
                                selectedExternalPlaceId = null
                                locationMessage = ""
                                showCityDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(city.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) {
                    Text("Закрыть")
                }
            }
        )
    }

    DisposableEffect(mapView) {
        MapKitFactory.getInstance().onStart()
        mapView.onStart()
        onDispose {
            mapView.onStop()
            MapKitFactory.getInstance().onStop()
        }
    }

    if (showAddDialog) {
        ModalBottomSheet(
            onDismissRequest = { if (!addLoading) showAddDialog = false },
            sheetState = addSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Новая точка сбора",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Основное", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = {
                                newTitle = it
                                addError = ""
                            },
                            label = { Text("Название точки") },
                            textStyle = inputTextStyle,
                            singleLine = true,
                            enabled = !addLoading,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newAddress,
                            onValueChange = {},
                            label = { Text("Адрес (по координате)") },
                            textStyle = inputTextStyle,
                            readOnly = true,
                            singleLine = true,
                            enabled = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = when {
                                resolvingAddress -> "Определяю ближайший адрес..."
                                selectedLat != null && selectedLng != null -> "Координаты: %.6f, %.6f".format(
                                    Locale.US,
                                    selectedLat,
                                    selectedLng
                                )
                                else -> "Координата не выбрана"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { imagePicker.launch("image/*") },
                                enabled = !addLoading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (newPhotoUri == null) "Добавить фото" else "Фото добавлено")
                            }
                            OutlinedButton(
                                onClick = {
                                    showAddDialog = false
                                    pickingPointMode = true
                                },
                                enabled = !addLoading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Сменить точку")
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Параметры площадки", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Есть освещение")
                            Switch(
                                checked = newHasLighting,
                                onCheckedChange = { newHasLighting = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                                    uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                enabled = !addLoading
                            )
                        }
                        Text("Состояние площадки")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PointCondition.entries.forEach { condition ->
                                FilterChip(
                                    selected = newCondition == condition,
                                    onClick = { newCondition = condition },
                                    label = { Text(condition.label, maxLines = 1) },
                                    modifier = Modifier.widthIn(min = 102.dp),
                                    enabled = !addLoading
                                )
                            }
                        }

                        Text("Категория площадки")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GroundType.entries.forEach { type ->
                                FilterChip(
                                    selected = newCategory == type,
                                    onClick = { newCategory = type },
                                    label = { Text(type.label, maxLines = 1) },
                                    enabled = !addLoading
                                )
                            }
                        }

                        Text("Шум / людность")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NoiseLevel.entries.forEach { level ->
                                FilterChip(
                                    selected = newNoiseLevel == level,
                                    onClick = { newNoiseLevel = level },
                                    label = { Text(level.label, maxLines = 1) },
                                    enabled = !addLoading
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Есть скамейки")
                            Switch(
                                checked = newHasBench,
                                onCheckedChange = { newHasBench = it },
                                enabled = !addLoading
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Есть раздевалки")
                            Switch(
                                checked = newHasChangingRoom,
                                onCheckedChange = { newHasChangingRoom = it },
                                enabled = !addLoading
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Тихая тренировка")
                                Text(
                                    "Тренировка без разговоров",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = newIsQuietTraining,
                                onCheckedChange = { newIsQuietTraining = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                                    uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                enabled = !addLoading
                            )
                        }
                    }
                }

                if (addError.isNotEmpty()) {
                    Text(addError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAddDialog = false },
                        enabled = !addLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Отмена")
                    }
                    Button(
                        onClick = {
                            val title = newTitle.trim()
                            val address = newAddress.trim().ifBlank { "Координаты: ${"%.6f".format(Locale.US, selectedLat ?: 0.0)}, ${"%.6f".format(Locale.US, selectedLng ?: 0.0)}" }
                            val latitude = selectedLat
                            val longitude = selectedLng
                            if (title.isBlank()) {
                                addError = "Введите название точки"
                                return@Button
                            }
                            if (latitude == null || longitude == null) {
                                addError = "Сначала выберите точку на карте"
                                return@Button
                            }
                            addLoading = true
                            addError = ""
                            scope.launch {
                                when (val result = CommunityRepository.createMapPoint(
                                    context = context,
                                    point = MapPoint(
                                        id = "",
                                        title = title,
                                        address = address,
                                        latitude = latitude,
                                        longitude = longitude,
                                        photoUri = newPhotoUri,
                                        hasLighting = newHasLighting,
                                        condition = newCondition,
                                        isQuietTraining = newIsQuietTraining,
                                        category = newCategory,
                                        noiseLevel = newNoiseLevel,
                                        hasBench = newHasBench,
                                        hasChangingRoom = newHasChangingRoom
                                    )
                                )) {
                                    is BackendResult.Success -> {
                                        selectedPointId = result.data.id
                                        showAddDialog = false
                                        newTitle = ""
                                        newAddress = ""
                                        selectedLat = null
                                        selectedLng = null
                                        newPhotoUri = null
                                        newHasLighting = false
                                        newCondition = PointCondition.MEDIUM
                                        newIsQuietTraining = false
                                        newCategory = GroundType.WORKOUT
                                        newNoiseLevel = NoiseLevel.MEDIUM
                                        newHasBench = false
                                        newHasChangingRoom = false
                                    }
                                    is BackendResult.Error -> {
                                        addError = result.message
                                    }
                                }
                                addLoading = false
                            }
                        },
                        enabled = !addLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        if (addLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Сохранить")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    if (!hasLocationPermission(context)) {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else if (!autoCentered) {
                        autoCentered = true
                        scope.launch {
                            val located = centerMapOnUserLocation(context, view)
                            if (located == null) {
                                autoCentered = false
                                locationMessage = "Не удалось получить геопозицию с точностью 10 м"
                            } else {
                                myLocationPoint = Point(located.latitude, located.longitude)
                                myLocationAccuracyMeters = if (located.hasAccuracy()) located.accuracy else null
                                locationMessage = "Точность геопозиции: ${((myLocationAccuracyMeters ?: REQUIRED_LOCATION_ACCURACY_METERS)).toInt()} м"
                            }
                        }
                    }
                    if (centerAfterPermission) {
                        centerAfterPermission = false
                        scope.launch {
                            val centered = centerMapOnUserLocation(context, view)
                            locationMessage = if (centered != null) {
                                myLocationPoint = Point(centered.latitude, centered.longitude)
                                myLocationAccuracyMeters = if (centered.hasAccuracy()) centered.accuracy else null
                                "Местоположение определено (${((myLocationAccuracyMeters ?: REQUIRED_LOCATION_ACCURACY_METERS)).toInt()} м)"
                            } else {
                                "Не удалось определить местоположение (нужна точность 10 м)"
                            }
                        }
                    }

                    val mapObjects = view.mapWindow.map.mapObjects
                    mapObjects.clear()
                    cameraPosition = view.mapWindow.map.cameraPosition
                    visibleBounds = view.mapWindow.map.visibleRegion.toGeoBounds()

                    visibleLocalPlaces.forEach { point ->
                        val isSelected = point.id == selectedPointId
                        val placemark = mapObjects.addPlacemark(
                            Point(point.latitude, point.longitude),
                            ImageProvider.fromResource(context, markerIconRes(point, isSelected))
                        )
                        placemark.userData = point.id
                        placemark.setIconStyle(IconStyle().setScale(AppState.mapPointScale))
                        placemark.addTapListener(markerTapListener)
                    }

                    visibleExternalPlaces.forEach { place ->
                        val isSelected = place.id == selectedExternalPlaceId
                        val placemark = mapObjects.addPlacemark(
                            Point(place.latitude, place.longitude),
                            ImageProvider.fromResource(context, externalMarkerIconRes())
                        )
                        placemark.userData = "ext:${place.id}"
                        val baseScale = (AppState.mapPointScale * 1.05f).coerceAtLeast(0.95f)
                        val markerScale = if (isSelected) baseScale * 1.16f else baseScale
                        placemark.setIconStyle(IconStyle().setScale(markerScale))
                        placemark.zIndex = if (isSelected) 20f else 12f
                        placemark.addTapListener(markerTapListener)
                    }

                    if (myLocationPoint == null) {
                        getBestLastKnownLocation(context, REQUIRED_LOCATION_ACCURACY_METERS)?.let {
                            myLocationPoint = Point(it.latitude, it.longitude)
                            myLocationAccuracyMeters = if (it.hasAccuracy()) it.accuracy else null
                        }
                    }
                    if (myLocationPoint != null) {
                        val accuracyCircle = mapObjects.addCircle(
                            Circle(myLocationPoint!!, REQUIRED_LOCATION_ACCURACY_METERS)
                        )
                        accuracyCircle.fillColor = android.graphics.Color.argb(35, 42, 92, 245)
                        accuracyCircle.strokeColor = android.graphics.Color.argb(130, 42, 92, 245)
                        accuracyCircle.strokeWidth = 1.5f

                        val myPlacemark = mapObjects.addPlacemark(
                            myLocationPoint!!,
                            ImageProvider.fromResource(context, R.drawable.ic_person)
                        )
                        myPlacemark.setIconStyle(IconStyle().setScale((AppState.mapPointScale * 1.15f).coerceAtLeast(0.9f)))
                        myPlacemark.zIndex = 30f
                    }

                    if (routeTargetPoint != null && myLocationPoint != null) {
                        val routeLine = mapObjects.addPolyline(
                            Polyline(listOf(myLocationPoint!!, routeTargetPoint!!))
                        )
                        routeLine.strokeWidth = 5f
                        routeLine.setStrokeColor(android.graphics.Color.argb(230, 42, 92, 245))
                        routeLine.zIndex = 18f
                    }

                    selectedPoint?.let {
                        view.mapWindow.map.move(
                            CameraPosition(Point(it.latitude, it.longitude), 14f, 0f, 0f)
                        )
                    }
                    selectedExternalPlace?.let {
                        view.mapWindow.map.move(
                            CameraPosition(Point(it.latitude, it.longitude), 14f, 0f, 0f)
                        )
                    }
                }
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = CircleShape,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .clickable { showCityDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(selectedCity.name, style = MaterialTheme.typography.labelLarge)
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Выбрать город",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp, top = 12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = CircleShape,
                tonalElevation = 2.dp
            ) {
                Text(
                    text = when {
                        weatherLoading -> "Погода..."
                        weatherInfo != null -> "${weatherInfo!!.temperatureC}°C"
                        weatherError.isNotBlank() -> "Нет погоды"
                        else -> "--°C"
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = CircleShape,
                tonalElevation = 2.dp
            ) {
                Text(
                    text = placesCount.toString(),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 58.dp, start = 12.dp, end = 12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterCategory == null,
                        onClick = { filterCategory = null },
                        label = { Text("Все типы") }
                    )
                    GroundType.entries.forEach { type ->
                        FilterChip(
                            selected = filterCategory == type,
                            onClick = { filterCategory = if (filterCategory == type) null else type },
                            label = { Text(type.label) }
                        )
                    }
                    FilterChip(
                        selected = filterLighting == true,
                        onClick = { filterLighting = if (filterLighting == true) null else true },
                        label = { Text("Освещено") }
                    )
                    FilterChip(
                        selected = filterQuietOnly,
                        onClick = { filterQuietOnly = !filterQuietOnly },
                        label = { Text("Тихие") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            filterCategory = null
                            filterLighting = null
                            filterQuietOnly = false
                        },
                        label = { Text("Сброс") }
                    )
                }
            }

            if (weatherInfo?.isCold == true) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 108.dp, start = 12.dp, end = 12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "На улице холодно (${weatherInfo?.temperatureC}°C): идите в зал или занимайтесь дома",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (locationMessage.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (weatherInfo?.isCold == true) 146.dp else 108.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = locationMessage,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (externalLoading) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = when {
                                locationMessage.isNotBlank() && weatherInfo?.isCold == true -> 184.dp
                                locationMessage.isNotBlank() -> 148.dp
                                weatherInfo?.isCold == true -> 146.dp
                                else -> 108.dp
                            }
                        ),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Загружаю внешние спортместа...",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else if (externalError.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = when {
                                locationMessage.isNotBlank() && weatherInfo?.isCold == true -> 184.dp
                                locationMessage.isNotBlank() -> 148.dp
                                weatherInfo?.isCold == true -> 146.dp
                                else -> 108.dp
                            }
                        ),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.95f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = externalError,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            MapActionPanel(
                expanded = actionPanelExpanded,
                pickingPointMode = pickingPointMode,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = bottomPadding.calculateBottomPadding() + 14.dp),
                onExpandToggle = { actionPanelExpanded = !actionPanelExpanded },
                onCreateEvent = {
                    onCreateEvent()
                    actionPanelExpanded = false
                },
                onPickPoint = {
                    if (pickingPointMode) {
                        pickCurrentMapCenter()
                        actionPanelExpanded = false
                    } else {
                        pickingPointMode = true
                        actionPanelExpanded = true
                        addError = ""
                        selectedPointId = null
                    }
                },
                onLocateMe = {
                    locationMessage = ""
                    if (!hasLocationPermission(context)) {
                        centerAfterPermission = true
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else {
                        scope.launch {
                            val centered = centerMapOnUserLocation(context, mapView)
                            locationMessage = if (centered != null) {
                                myLocationPoint = Point(centered.latitude, centered.longitude)
                                myLocationAccuracyMeters = if (centered.hasAccuracy()) centered.accuracy else null
                                "Местоположение определено (${((myLocationAccuracyMeters ?: REQUIRED_LOCATION_ACCURACY_METERS)).toInt()} м)"
                            } else {
                                "Не удалось определить местоположение (нужна точность 10 м)"
                            }
                        }
                    }
                    actionPanelExpanded = false
                },
                onSoftStartActivated = {
                    filterQuietOnly = true
                    filterLighting = true
                    locationMessage = "Мягкий старт включён: тихие и освещённые места"
                    actionPanelExpanded = false
                }
            )

            if (pickingPointMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (locationMessage.isNotBlank()) 148.dp else 108.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Передвиньте карту и нажмите ✓",
                            style = MaterialTheme.typography.labelMedium
                        )
                        TextButton(onClick = { pickingPointMode = false }) {
                            Text("Отмена")
                        }
                    }
                }
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "Точка выбора",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 24.dp)
                )
            }

            if (selectedPoint != null && !pickingPointMode) {
                val stats = calculatePointStats(selectedPoint.id)
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = bottomPadding.calculateBottomPadding() + 12.dp
                        ),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedPoint.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { selectedPointId = null }) {
                                Icon(
                                    imageVector = Icons.Default.ArrowBack,
                                    contentDescription = "Назад к карте"
                                )
                            }
                        }
                        Text(
                            text = selectedPoint.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { showPointDetailsDialog = true },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text("Открыть описание")
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniInfoPill("Тренировок ${stats.trainingsCount}")
                            MiniInfoPill("Время ${formatHoursDetailed(stats.totalDurationMinutes)}")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        InfoLine("Состояние площадки", selectedPoint.condition.label)
                        InfoLine("Безопасно вечером", if (selectedPoint.hasLighting) "Да (освещено)" else "Нет")
                        InfoLine("Категория", selectedPoint.category.label)
                        InfoLine("Шум/людность", selectedPoint.noiseLevel.label)
                        InfoLine("Скамейки", if (selectedPoint.hasBench) "Есть" else "Нет")
                        InfoLine("Раздевалки", if (selectedPoint.hasChangingRoom) "Есть" else "Нет")
                        InfoLine("Тихая тренировка", if (selectedPoint.isQuietTraining) "Да" else "Нет")
                        InfoLine("Неловкость", selectedPoint.discomfortVotes.toString())
                        InfoLine("Фото", if (selectedPoint.photoUri.isNullOrBlank()) "Нет" else "Добавлено")

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val preciseLocation = resolveUserLocation(context, REQUIRED_LOCATION_ACCURACY_METERS)
                                        if (preciseLocation == null || !isLocationAccurateEnough(preciseLocation, REQUIRED_LOCATION_ACCURACY_METERS)) {
                                            locationMessage = "Не удалось построить маршрут: нужна точность 10 м"
                                            return@launch
                                        }
                                        myLocationPoint = Point(preciseLocation.latitude, preciseLocation.longitude)
                                        myLocationAccuracyMeters = preciseLocation.accuracy.takeIf { preciseLocation.hasAccuracy() }
                                        routeTargetPoint = Point(selectedPoint.latitude, selectedPoint.longitude)
                                        locationMessage = "Маршрут до точки построен"
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Маршрут")
                            }
                            Button(
                                onClick = onCreateEvent,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Создать тренировку")
                            }
                        }
                        TextButton(
                            onClick = {
                                selectedPointId = null
                                routeTargetPoint = null
                            },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text("Снять выбор")
                        }
                    }
                }
            }

            if (selectedExternalPlace != null && !pickingPointMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = bottomPadding.calculateBottomPadding() + 12.dp
                        ),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedExternalPlace.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { selectedExternalPlaceId = null }) {
                                Icon(
                                    imageVector = Icons.Default.ArrowBack,
                                    contentDescription = "Назад к карте"
                                )
                            }
                        }
                        Text(
                            text = selectedExternalPlace.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniInfoPill("Внешняя карта")
                            MiniInfoPill(selectedExternalPlace.category.label)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        InfoLine(
                            "Освещение",
                            when (selectedExternalPlace.hasLighting) {
                                true -> "Есть"
                                false -> "Нет"
                                null -> "Неизвестно"
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val preciseLocation = resolveUserLocation(context, REQUIRED_LOCATION_ACCURACY_METERS)
                                    if (preciseLocation == null || !isLocationAccurateEnough(preciseLocation, REQUIRED_LOCATION_ACCURACY_METERS)) {
                                        locationMessage = "Не удалось построить маршрут: нужна точность 10 м"
                                        return@launch
                                    }
                                    myLocationPoint = Point(preciseLocation.latitude, preciseLocation.longitude)
                                    myLocationAccuracyMeters = preciseLocation.accuracy.takeIf { preciseLocation.hasAccuracy() }
                                    routeTargetPoint = Point(selectedExternalPlace.latitude, selectedExternalPlace.longitude)
                                    locationMessage = "Маршрут до точки построен"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Маршрут до точки")
                        }
                        TextButton(
                            onClick = { showPointDetailsDialog = true },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text("Открыть описание")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapActionPanel(
    expanded: Boolean,
    pickingPointMode: Boolean,
    modifier: Modifier = Modifier,
    onExpandToggle: () -> Unit,
    onCreateEvent: () -> Unit,
    onPickPoint: () -> Unit,
    onLocateMe: () -> Unit,
    onSoftStartActivated: () -> Unit
) {
    val toggleRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        label = "mapActionsToggle"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallMapActionButton(
                    onClick = onCreateEvent,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_dumbbell),
                        contentDescription = "Создать сбор",
                        modifier = Modifier.size(18.dp)
                    )
                }
                SmallMapActionButton(
                    onClick = onPickPoint,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = if (pickingPointMode) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = if (pickingPointMode) "Подтвердить точку" else "Новая точка",
                        modifier = Modifier.size(18.dp)
                    )
                }
                SmallMapActionButton(
                    onClick = onLocateMe,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Моё местоположение",
                        modifier = Modifier.size(18.dp)
                    )
                }
                SoftStartHoldCircleButton(onActivated = onSoftStartActivated)
            }
        }

        FloatingActionButton(
            onClick = onExpandToggle,
            modifier = Modifier.size(52.dp),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Панель действий",
                modifier = Modifier
                    .size(20.dp)
                    .rotate(toggleRotation)
            )
        }
    }
}

@Composable
private fun SmallMapActionButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    icon: @Composable () -> Unit
) {
    FloatingActionButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        containerColor = containerColor,
        contentColor = contentColor
    ) {
        icon()
    }
}

@Composable
private fun SoftStartHoldCircleButton(
    onActivated: () -> Unit
) {
    val holdDurationMs = 3000L
    val scope = rememberCoroutineScope()
    var holdProgress by remember { mutableStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var holdJob by remember { mutableStateOf<Job?>(null) }
    val scale by animateFloatAsState(
        targetValue = if (isHolding) 1f + (holdProgress * 0.14f) else 1f,
        label = "softStartHoldScale"
    )

    Surface(
        modifier = Modifier
            .size(44.dp)
            .scale(scale)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        holdProgress = 0f
                        holdJob?.cancel()
                        holdJob = scope.launch {
                            val step = 30L
                            var elapsed = 0L
                            while (elapsed < holdDurationMs) {
                                delay(step)
                                elapsed += step
                                holdProgress = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
                            }
                            onActivated()
                            isHolding = false
                            holdProgress = 0f
                        }
                        tryAwaitRelease()
                        isHolding = false
                        holdJob?.cancel()
                        holdProgress = 0f
                    }
                )
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = holdProgress,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
            )
            Icon(
                painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_athlete),
                contentDescription = "Мягкий старт",
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MiniInfoPill(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = CircleShape
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun markerIconRes(point: MapPoint, isSelected: Boolean): Int {
    if (isSelected) return android.R.drawable.star_big_on
    return when (point.condition) {
        PointCondition.EXCELLENT -> android.R.drawable.presence_online
        PointCondition.MEDIUM -> android.R.drawable.presence_away
        PointCondition.BAD -> android.R.drawable.presence_busy
    }
}

private fun externalMarkerIconRes(): Int {
    return R.drawable.ic_map_external_marker
}

private fun calculatePointStats(pointId: String): GroundStats {
    val events = AppState.eventsForGround(pointId)
    return GroundStats(
        trainingsCount = events.size,
        totalDurationMinutes = events.sumOf { it.durationMinutes }
    )
}

private fun formatHoursDetailed(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return when {
        hours == 0 -> "$mins мин"
        mins == 0 -> "$hours ч"
        else -> "$hours ч $mins мин"
    }
}

private fun applyLocalMapFilters(
    points: List<MapPoint>,
    category: GroundType?,
    lighting: Boolean?,
    quietOnly: Boolean
): List<MapPoint> {
    return points.filter { point ->
        (category == null || point.category == category) &&
            (lighting == null || point.hasLighting == lighting) &&
            (!quietOnly || point.isQuietTraining)
    }
}

private fun applyExternalMapFilters(
    points: List<ExternalSportPlace>,
    category: GroundType?,
    lighting: Boolean?,
    quietOnly: Boolean
): List<ExternalSportPlace> {
    return points.filter { point ->
        (category == null || point.category == category) &&
            (lighting == null || point.hasLighting == lighting) &&
            (!quietOnly || point.isQuietTraining == true)
    }
}

private fun visibleSportPlaces(points: List<MapPoint>, camera: CameraPosition): List<MapPoint> {
    val zoom = camera.zoom
    if (zoom <= 10.5f) return points

    val radiusMeters = when {
        zoom >= 15f -> 2_500.0
        zoom >= 13f -> 8_000.0
        zoom >= 11f -> 25_000.0
        else -> 45_000.0
    }
    val centerLat = camera.target.latitude
    val centerLon = camera.target.longitude
    return points.filter { point ->
        distanceMeters(centerLat, centerLon, point.latitude, point.longitude) <= radiusMeters
    }
}

private fun mapExternalCategory(sportRaw: String, leisureRaw: String, title: String): GroundType {
    val sport = sportRaw.lowercase()
    val leisure = leisureRaw.lowercase()
    val text = "$sport $leisure ${title.lowercase()}"

    return when {
        text.contains("run") || text.contains("jog") || text.contains("athlet") || text.contains("бег") -> GroundType.RUNNING
        text.contains("stretch") || text.contains("yoga") || text.contains("pilates") || text.contains("растяж") -> GroundType.STRETCHING
        text.contains("pull") || text.contains("bar") || text.contains("turnik") || text.contains("турник") -> GroundType.PULLUP_BARS
        else -> GroundType.WORKOUT
    }
}

private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadius = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
        kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
        kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
    val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
    return earthRadius * c
}

private fun com.yandex.mapkit.map.VisibleRegion.toGeoBounds(): GeoBounds {
    val lats = listOf(topLeft.latitude, topRight.latitude, bottomLeft.latitude, bottomRight.latitude)
    val lons = listOf(topLeft.longitude, topRight.longitude, bottomLeft.longitude, bottomRight.longitude)
    return GeoBounds(
        south = lats.minOrNull() ?: 0.0,
        west = lons.minOrNull() ?: 0.0,
        north = lats.maxOrNull() ?: 0.0,
        east = lons.maxOrNull() ?: 0.0
    )
}

private suspend fun loadExternalSportPlaces(bounds: GeoBounds): BackendResult<List<ExternalSportPlace>> = withContext(Dispatchers.IO) {
    return@withContext try {
        val latSpan = (bounds.north - bounds.south).coerceAtLeast(0.0)
        val lonSpan = (bounds.east - bounds.west).coerceAtLeast(0.0)
        if (latSpan * lonSpan > 3.0) {
            return@withContext BackendResult.Success(emptyList())
        }

        val query = """
            [out:json][timeout:20];
            (
              node["leisure"="fitness_station"](${bounds.south},${bounds.west},${bounds.north},${bounds.east});
              node["leisure"="sports_centre"](${bounds.south},${bounds.west},${bounds.north},${bounds.east});
              node["sport"](${bounds.south},${bounds.west},${bounds.north},${bounds.east});
              way["leisure"="fitness_station"](${bounds.south},${bounds.west},${bounds.north},${bounds.east});
              way["leisure"="sports_centre"](${bounds.south},${bounds.west},${bounds.north},${bounds.east});
              way["sport"](${bounds.south},${bounds.west},${bounds.north},${bounds.east});
            );
            out center 300;
        """.trimIndent()

        val bodyValue = "data=" + URLEncoder.encode(query, "UTF-8")
        var lastError: String? = null
        for (endpoint in overpassEndpoints) {
            val request = Request.Builder()
                .url(endpoint)
                .post(bodyValue.toRequestBody("application/x-www-form-urlencoded; charset=utf-8".toMediaType()))
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "TrainTogether/1.0 (Android)")
                .build()
            val responseText = try {
                externalHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Ошибка подгрузки внешних мест: ${response.code}")
                    }
                    response.body?.string().orEmpty()
                }
            } catch (e: Exception) {
                lastError = e.message
                continue
            }

            if (responseText.isBlank()) {
                continue
            }
            if (!responseText.trimStart().startsWith("{")) {
                lastError = "Сервис внешних мест временно недоступен"
                continue
            }

            val parsed = parseExternalPlacesResponse(responseText)
            return@withContext BackendResult.Success(parsed.distinctBy { it.id })
        }
        BackendResult.Error(lastError ?: "Не удалось загрузить внешние спортивные места")
    } catch (e: Exception) {
        BackendResult.Error(e.message ?: "Не удалось загрузить внешние спортивные места")
    }
}

private fun parseExternalPlacesResponse(responseText: String): List<ExternalSportPlace> {
    val root = JSONObject(responseText)
    val elements = root.optJSONArray("elements")
    val places = mutableListOf<ExternalSportPlace>()
    if (elements == null) return places

    for (i in 0 until elements.length()) {
        val item = elements.optJSONObject(i) ?: continue
        val type = item.optString("type")
        val rawId = item.optLong("id")

        val lat = when {
            item.has("lat") -> item.optDouble("lat")
            item.has("center") -> item.optJSONObject("center")?.optDouble("lat") ?: Double.NaN
            else -> Double.NaN
        }
        val lon = when {
            item.has("lon") -> item.optDouble("lon")
            item.has("center") -> item.optJSONObject("center")?.optDouble("lon") ?: Double.NaN
            else -> Double.NaN
        }
        if (!lat.isFinite() || !lon.isFinite()) continue

        val tags = item.optJSONObject("tags")
        val sport = tags?.optString("sport").orEmpty()
        val leisure = tags?.optString("leisure").orEmpty()
        if (sport.isBlank() && leisure.isBlank()) continue

        val title = tags?.optString("name")?.takeIf { it.isNotBlank() }
            ?: tags?.optString("official_name")?.takeIf { it.isNotBlank() }
            ?: sport.takeIf { it.isNotBlank() }?.replace('_', ' ')
            ?: leisure.takeIf { it.isNotBlank() }?.replace('_', ' ')
            ?: "Спортивное место"
        val category = mapExternalCategory(
            sportRaw = sport,
            leisureRaw = leisure,
            title = title
        )
        val litTag = tags?.optString("lit").orEmpty().lowercase()
        val hasLighting = when (litTag) {
            "yes", "true", "1" -> true
            "no", "false", "0" -> false
            else -> null
        }

        val addrStreet = tags?.optString("addr:street").orEmpty()
        val addrHouse = tags?.optString("addr:housenumber").orEmpty()
        val city = tags?.optString("addr:city").orEmpty()
        val address = listOf(
            listOf(addrStreet, addrHouse).filter { it.isNotBlank() }.joinToString(" "),
            city
        ).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Адрес не указан" }

        places += ExternalSportPlace(
            id = "osm_${type}_$rawId",
            title = title.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("ru")) else it.toString() },
            address = address,
            latitude = lat,
            longitude = lon,
            category = category,
            hasLighting = hasLighting,
            isQuietTraining = null
        )
    }
    return places
}

private suspend fun loadWeatherForCity(city: CityOption): BackendResult<WeatherInfo> = withContext(Dispatchers.IO) {
    return@withContext try {
        val url = "https://api.open-meteo.com/v1/forecast?" +
            "latitude=${city.point.latitude}&longitude=${city.point.longitude}" +
            "&current=temperature_2m,weather_code&timezone=auto"
        val request = Request.Builder()
            .url(url)
            .get()
            .addHeader("Accept", "application/json")
            .addHeader("User-Agent", "TrainTogether/1.0 (Android)")
            .build()
        externalHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return@withContext BackendResult.Error("Не удалось загрузить погоду")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) {
                return@withContext BackendResult.Error("Погода недоступна")
            }
            val root = JSONObject(body)
            val current = root.optJSONObject("current")
                ?: return@withContext BackendResult.Error("Погода недоступна")
            val temperatureRaw = current.optDouble("temperature_2m", Double.NaN)
            if (!temperatureRaw.isFinite()) {
                return@withContext BackendResult.Error("Погода недоступна")
            }
            val weatherCode = current.optInt("weather_code", -1)
            val roundedTemp = temperatureRaw.roundToInt()
            BackendResult.Success(
                WeatherInfo(
                    temperatureC = roundedTemp,
                    description = weatherCodeToDescription(weatherCode),
                    isCold = roundedTemp <= 5
                )
            )
        }
    } catch (e: Exception) {
        BackendResult.Error(e.message ?: "Не удалось загрузить погоду")
    }
}

private fun weatherCodeToDescription(code: Int): String {
    return when (code) {
        0 -> "Ясно"
        1, 2 -> "Малооблачно"
        3 -> "Пасмурно"
        45, 48 -> "Туман"
        51, 53, 55, 56, 57 -> "Морось"
        61, 63, 65, 66, 67 -> "Дождь"
        71, 73, 75, 77 -> "Снег"
        80, 81, 82 -> "Ливень"
        85, 86 -> "Снегопад"
        95, 96, 99 -> "Гроза"
        else -> "Без уточнения"
    }
}

private fun Double.formatRounded(decimals: Int): String {
    return "%.${decimals}f".format(Locale.US, this)
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@SuppressLint("MissingPermission")
private suspend fun centerMapOnUserLocation(context: Context, mapView: MapView): Location? {
    val best = resolveUserLocation(context, REQUIRED_LOCATION_ACCURACY_METERS) ?: return null
    if (!isLocationAccurateEnough(best, REQUIRED_LOCATION_ACCURACY_METERS)) return null
    mapView.mapWindow.map.move(
        CameraPosition(Point(best.latitude, best.longitude), 15f, 0f, 0f)
    )
    return best
}

@SuppressLint("MissingPermission")
private fun getBestLastKnownLocation(
    context: Context,
    maxAccuracyMeters: Float? = null
): Location? {
    if (!hasLocationPermission(context)) return null
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val gpsEnabled = runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
    val networkEnabled = runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
    if (!gpsEnabled && !networkEnabled) return null

    val candidates = mutableListOf<Location>()
    runCatching { locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()?.let { candidates.add(it) }
    runCatching { locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()?.let { candidates.add(it) }
    runCatching { locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) }.getOrNull()?.let { candidates.add(it) }
    val filtered = maxAccuracyMeters?.let { accuracy ->
        candidates.filter { isLocationAccurateEnough(it, accuracy) }
    } ?: candidates
    return filtered.maxByOrNull { it.time }
}

@SuppressLint("MissingPermission")
private suspend fun resolveUserLocation(
    context: Context,
    desiredAccuracyMeters: Float = REQUIRED_LOCATION_ACCURACY_METERS
): Location? {
    if (!hasLocationPermission(context)) return null
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

    val accurateLastKnown = getBestLastKnownLocation(context, desiredAccuracyMeters)
    if (accurateLastKnown != null && isLocationFresh(accurateLastKnown)) {
        return accurateLastKnown
    }

    val lastKnown = getBestLastKnownLocation(context)
    if (lastKnown != null && isLocationFresh(lastKnown)) {
        if (isLocationAccurateEnough(lastKnown, desiredAccuracyMeters)) return lastKnown
    }

    val gpsEnabled = runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
    val networkEnabled = runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
    val providers = buildList {
        if (gpsEnabled) add(LocationManager.GPS_PROVIDER)
        if (networkEnabled) add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
    }.distinct()

    var bestCandidate: Location? = null
    for (provider in providers) {
        val current = getCurrentLocationOnce(locationManager, provider, context)
        if (current != null) {
            if (isLocationAccurateEnough(current, desiredAccuracyMeters)) {
                return current
            }
            bestCandidate = chooseMoreAccurateLocation(bestCandidate, current)
        }
    }

    return chooseMoreAccurateLocation(bestCandidate, lastKnown)
}

private fun isLocationAccurateEnough(location: Location, desiredAccuracyMeters: Float): Boolean {
    return location.hasAccuracy() && location.accuracy <= desiredAccuracyMeters
}

private fun chooseMoreAccurateLocation(current: Location?, candidate: Location?): Location? {
    if (candidate == null) return current
    if (current == null) return candidate

    val currentAccuracy = if (current.hasAccuracy()) current.accuracy else Float.MAX_VALUE
    val candidateAccuracy = if (candidate.hasAccuracy()) candidate.accuracy else Float.MAX_VALUE
    return when {
        candidateAccuracy < currentAccuracy -> candidate
        candidateAccuracy > currentAccuracy -> current
        candidate.time > current.time -> candidate
        else -> current
    }
}

private fun isLocationFresh(location: Location): Boolean {
    val ageMs = System.currentTimeMillis() - location.time
    return ageMs in 0..(10 * 60 * 1000)
}

@SuppressLint("MissingPermission")
private suspend fun getCurrentLocationOnce(
    locationManager: LocationManager,
    provider: String,
    context: Context
): Location? = suspendCancellableCoroutine { continuation ->
    val signal = CancellationSignal()
    continuation.invokeOnCancellation { signal.cancel() }
    runCatching {
        locationManager.getCurrentLocation(
            provider,
            signal,
            ContextCompat.getMainExecutor(context)
        ) { location ->
            if (continuation.isActive) {
                continuation.resume(location)
            }
        }
    }.onFailure {
        if (continuation.isActive) continuation.resume(null)
    }
}

private suspend fun reverseGeocodeByPoint(context: Context, point: Point): String? = withContext(Dispatchers.IO) {
    return@withContext try {
        val geocoder = Geocoder(context, Locale("ru"))
        @Suppress("DEPRECATION")
        val result = geocoder.getFromLocation(point.latitude, point.longitude, 1)
        result?.firstOrNull()?.getAddressLine(0)
    } catch (_: Exception) {
        null
    }
}
