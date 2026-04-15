package com.example.myapplication

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.myapplication.data.AppState
import com.example.myapplication.navigation.AppNavigation
import com.example.myapplication.notifications.NotificationHelper
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.yandex.mapkit.MapKitFactory

class MainActivity : ComponentActivity() {
    companion object {
        private const val YANDEX_MAPKIT_API_KEY = "06449a25-3cff-419c-9731-02a1a1070dec"
        private var isMapKitInitialized = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!isMapKitInitialized) {
            MapKitFactory.setApiKey(YANDEX_MAPKIT_API_KEY)
            MapKitFactory.initialize(this)
            isMapKitInitialized = true
        }

        // Load saved settings
        val settings = getSharedPreferences("settings", Context.MODE_PRIVATE)
        AppState.isDarkTheme         = settings.getBoolean("dark_theme", false)
        AppState.notificationsEnabled = settings.getBoolean("notifications_on", true)
        AppState.notifyMinutesBefore  = settings.getInt("notify_minutes", 30)
        AppState.mapPointScale        = settings.getFloat("map_point_scale", 1.0f)
        AppState.mainTabIndex         = settings.getInt("main_tab", 0)
        handleIncomingIntent(intent)

        // Create notification channel
        NotificationHelper.createChannel(this)

        // Request POST_NOTIFICATIONS permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = AppState.isDarkTheme) {
                AppNavigation()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        val eventId = extractEventIdFromUri(data) ?: return
        AppState.pendingJoinEventId = eventId
        AppState.mainTabIndex = 3
        val settings = getSharedPreferences("settings", Context.MODE_PRIVATE)
        settings.edit().putInt("main_tab", 3).apply()
    }

    private fun extractEventIdFromUri(uri: Uri): String? {
        val candidates = mutableListOf<String>()
        candidates += uri.getQueryParameter("eventId").orEmpty()
        candidates += uri.getQueryParameter("event_id").orEmpty()
        candidates += uri.getQueryParameter("id").orEmpty()
        uri.pathSegments.lastOrNull()?.let { candidates += it }
        if (uri.host?.equals("event", ignoreCase = true) == true) {
            uri.pathSegments.firstOrNull()?.let { candidates += it }
        }
        return candidates
            .map { it.trim() }
            .firstOrNull { it.matches(Regex("[A-Za-z0-9_-]{1,80}")) }
    }
}
