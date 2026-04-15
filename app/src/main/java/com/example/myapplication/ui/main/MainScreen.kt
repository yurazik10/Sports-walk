package com.example.myapplication.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.data.AppState
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.repository.CommunityRepository
import com.example.myapplication.ui.events.EventsScreen
import com.example.myapplication.ui.lessons.LessonsScreen
import com.example.myapplication.ui.map.MapScreen
import com.example.myapplication.ui.profile.ProfileScreen
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MainTab { MAP, LESSONS, FRIENDS, EVENTS, PROFILE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onCreateEvent: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val settings = remember(context) { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val initialTab = remember {
        val saved = AppState.mainTabIndex
        if (!settings.getBoolean("main_tab_v2", false)) {
            val migrated = when (saved) {
                1 -> 2
                2 -> 3
                3 -> 4
                else -> saved
            }.coerceIn(0, 4)
            settings.edit()
                .putInt("main_tab", migrated)
                .putBoolean("main_tab_v2", true)
                .apply()
            AppState.mainTabIndex = migrated
            migrated
        } else {
            saved.coerceIn(0, 4)
        }
    }
    var tabIndex = remember { mutableIntStateOf(initialTab) }
    val scope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()
    var isSynced by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var syncError by remember { mutableStateOf<String?>(null) }

    suspend fun syncAllData() {
        isRefreshing = true
        when (val result = CommunityRepository.syncAll(context)) {
            is BackendResult.Success -> {
                isSynced = true
                syncError = null
            }
            is BackendResult.Error -> {
                syncError = result.message
            }
        }
        isRefreshing = false
    }

    LaunchedEffect(Unit) {
        if (!isSynced) {
            syncAllData()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            when (val result = CommunityRepository.syncAll(context)) {
                is BackendResult.Success -> {
                    isSynced = true
                    syncError = null
                }
                is BackendResult.Error -> {
                    syncError = result.message
                }
            }
        }
    }

    fun setTab(index: Int) {
        tabIndex.intValue = index
        AppState.mainTabIndex = index
        settings.edit().putInt("main_tab", index).apply()
    }

    LaunchedEffect(AppState.pendingJoinEventId) {
        if (!AppState.pendingJoinEventId.isNullOrBlank()) {
            setTab(3)
        }
    }

    val tab = when (tabIndex.intValue) {
        1 -> MainTab.LESSONS
        2 -> MainTab.FRIENDS
        3 -> MainTab.EVENTS
        4 -> MainTab.PROFILE
        else -> MainTab.MAP
    }

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onSurface,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
    )

    Scaffold(
        bottomBar = {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 8.dp,
                shadowElevation = 14.dp,
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            ) {
                NavigationBar(
                    tonalElevation = 0.dp,
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    modifier = Modifier.height(72.dp)
                ) {
                    NavigationBarItem(
                        selected = tab == MainTab.MAP,
                        onClick = { setTab(0) },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_map),
                                contentDescription = "Карта"
                            )
                        },
                        label = { Text("Карта") },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = tab == MainTab.LESSONS,
                        onClick = { setTab(1) },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_athlete),
                                contentDescription = "Уроки"
                            )
                        },
                        label = { Text("Уроки") },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = tab == MainTab.FRIENDS,
                        onClick = { setTab(2) },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_group),
                                contentDescription = "Друзья"
                            )
                        },
                        label = { Text("Друзья") },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = tab == MainTab.EVENTS,
                        onClick = { setTab(3) },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chat),
                                contentDescription = "Сборы"
                            )
                        },
                        label = { Text("Сборы") },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = tab == MainTab.PROFILE,
                        onClick = { setTab(4) },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_person),
                                contentDescription = "Профиль"
                            )
                        },
                        label = { Text("Профиль") },
                        colors = navItemColors
                    )
                }
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            state = pullToRefreshState,
            isRefreshing = isRefreshing,
            onRefresh = {
                if (!isRefreshing) {
                    scope.launch {
                        syncAllData()
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            when (tab) {
                MainTab.MAP -> MapScreen(
                    onCreateEvent = onCreateEvent,
                    bottomPadding = innerPadding
                )
                MainTab.LESSONS -> LessonsScreen(bottomPadding = innerPadding)
                MainTab.EVENTS -> EventsScreen(
                    onCreateEvent = onCreateEvent,
                    bottomPadding = innerPadding
                )
                MainTab.PROFILE -> ProfileScreen(
                    onOpenSettings = onOpenSettings,
                    onLogout = onLogout,
                    bottomPadding = innerPadding
                )
                MainTab.FRIENDS -> com.example.myapplication.ui.friends.FriendsScreen(bottomPadding = innerPadding)
            }

            syncError?.let { message ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
