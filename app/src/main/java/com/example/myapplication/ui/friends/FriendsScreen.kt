package com.example.myapplication.ui.friends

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.model.FriendProfile
import com.example.myapplication.data.model.FriendRelationStatus
import com.example.myapplication.data.model.FriendsState
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.repository.CommunityRepository
import kotlinx.coroutines.launch

private enum class FriendsTab(val label: String) {
    FRIENDS("Друзья"),
    REQUESTS("Заявки"),
    SEARCH("Найти")
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FriendsScreen(
    bottomPadding: PaddingValues = PaddingValues()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tabIndex by remember { mutableIntStateOf(0) }
    var friendsState by remember { mutableStateOf(FriendsState()) }
    var loading by remember { mutableStateOf(false) }
    var actionLoadingUserId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf("") }

    var query by remember { mutableStateOf("") }
    var searchLoading by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<FriendProfile>>(emptyList()) }

    fun loadFriendsState() {
        scope.launch {
            loading = true
            when (val result = CommunityRepository.getFriendsState(context)) {
                is BackendResult.Success -> {
                    friendsState = result.data
                    errorMessage = ""
                }
                is BackendResult.Error -> {
                    errorMessage = result.message
                }
            }
            loading = false
        }
    }

    fun performAction(
        userId: String,
        action: suspend () -> BackendResult<Unit>,
        onSuccess: (() -> Unit)? = null
    ) {
        scope.launch {
            actionLoadingUserId = userId
            when (val result = action()) {
                is BackendResult.Success -> {
                    errorMessage = ""
                    onSuccess?.invoke()
                    loadFriendsState()
                }
                is BackendResult.Error -> {
                    errorMessage = result.message
                }
            }
            actionLoadingUserId = null
        }
    }

    fun runSearch() {
        if (query.isBlank()) {
            searchResults = emptyList()
            return
        }
        scope.launch {
            searchLoading = true
            when (val result = CommunityRepository.searchUsers(context, query.trim(), 20)) {
                is BackendResult.Success -> {
                    searchResults = result.data
                    errorMessage = ""
                }
                is BackendResult.Error -> {
                    errorMessage = result.message
                }
            }
            searchLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadFriendsState()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Друзья", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = { loadFriendsState() }) {
                        Text("Обновить")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(bottom = bottomPadding.calculateBottomPadding())
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FriendsTab.entries.forEachIndexed { index, tab ->
                    FilterChip(
                        selected = tabIndex == index,
                        onClick = { tabIndex = index },
                        label = { Text(tab.label) }
                    )
                }
            }

            if (errorMessage.isNotBlank()) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (FriendsTab.entries[tabIndex]) {
                FriendsTab.FRIENDS -> {
                    if (loading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (friendsState.friends.isEmpty()) {
                        EmptyState("Пока нет друзей")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(friendsState.friends, key = { it.id }) { friend ->
                                FriendCard(
                                    friend = friend,
                                    actionLoading = actionLoadingUserId == friend.id,
                                    primaryLabel = "Удалить",
                                    onPrimaryClick = {
                                        performAction(friend.id, action = {
                                            CommunityRepository.removeFriend(context, friend.id)
                                        })
                                    }
                                )
                            }
                        }
                    }
                }

                FriendsTab.REQUESTS -> {
                    if (loading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                Text(
                                    text = "Входящие",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (friendsState.incoming.isEmpty()) {
                                item { EmptyState("Нет входящих заявок") }
                            } else {
                                items(friendsState.incoming, key = { it.id }) { friend ->
                                    FriendCard(
                                        friend = friend,
                                        actionLoading = actionLoadingUserId == friend.id,
                                        primaryLabel = "Принять",
                                        secondaryLabel = "Отклонить",
                                        onPrimaryClick = {
                                            performAction(friend.id, action = {
                                                CommunityRepository.respondFriendRequest(context, friend.id, accept = true)
                                            })
                                        },
                                        onSecondaryClick = {
                                            performAction(friend.id, action = {
                                                CommunityRepository.respondFriendRequest(context, friend.id, accept = false)
                                            })
                                        }
                                    )
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Исходящие",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (friendsState.outgoing.isEmpty()) {
                                item { EmptyState("Нет исходящих заявок") }
                            } else {
                                items(friendsState.outgoing, key = { it.id }) { friend ->
                                    FriendCard(
                                        friend = friend,
                                        actionLoading = actionLoadingUserId == friend.id,
                                        primaryLabel = "Отменить",
                                        onPrimaryClick = {
                                            performAction(friend.id, action = {
                                                CommunityRepository.removeFriend(context, friend.id)
                                            })
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                FriendsTab.SEARCH -> {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("Логин, почта или город") }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { runSearch() },
                                enabled = !searchLoading
                            ) {
                                Text("Найти")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (searchLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        } else if (query.isNotBlank() && searchResults.isEmpty()) {
                            EmptyState("Ничего не найдено")
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(searchResults, key = { it.id }) { user ->
                                    val relation = user.relationStatus
                                    val primaryLabel = when (relation) {
                                        FriendRelationStatus.NONE, FriendRelationStatus.DECLINED -> "Добавить"
                                        FriendRelationStatus.OUTGOING_PENDING -> "Отправлено"
                                        FriendRelationStatus.INCOMING_PENDING -> "Принять"
                                        FriendRelationStatus.ACCEPTED -> "В друзьях"
                                        FriendRelationStatus.BLOCKED -> "Недоступно"
                                    }
                                    val canClickPrimary = relation == FriendRelationStatus.NONE ||
                                        relation == FriendRelationStatus.DECLINED ||
                                        relation == FriendRelationStatus.INCOMING_PENDING

                                    FriendCard(
                                        friend = user,
                                        actionLoading = actionLoadingUserId == user.id,
                                        primaryLabel = primaryLabel,
                                        secondaryLabel = when (relation) {
                                            FriendRelationStatus.ACCEPTED -> "Удалить"
                                            FriendRelationStatus.OUTGOING_PENDING -> "Отменить"
                                            else -> null
                                        },
                                        primaryEnabled = canClickPrimary,
                                        onPrimaryClick = {
                                            when (relation) {
                                                FriendRelationStatus.INCOMING_PENDING -> {
                                                    performAction(user.id, action = {
                                                        CommunityRepository.respondFriendRequest(context, user.id, accept = true)
                                                    }, onSuccess = { runSearch() })
                                                }
                                                FriendRelationStatus.NONE, FriendRelationStatus.DECLINED -> {
                                                    performAction(user.id, action = {
                                                        CommunityRepository.sendFriendRequest(context, user.id)
                                                    }, onSuccess = { runSearch() })
                                                }
                                                else -> Unit
                                            }
                                        },
                                        onSecondaryClick = {
                                            performAction(user.id, action = {
                                                CommunityRepository.removeFriend(context, user.id)
                                            }, onSuccess = { runSearch() })
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun FriendCard(
    friend: FriendProfile,
    actionLoading: Boolean,
    primaryLabel: String,
    secondaryLabel: String? = null,
    primaryEnabled: Boolean = true,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = friend.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = friend.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Город: ${friend.city ?: "Не указан"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Эмпатия: ${friend.empathyPoints} • Надёжность: ${friend.reliabilityPoints}",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrimaryClick,
                    enabled = primaryEnabled && !actionLoading
                ) {
                    Text(primaryLabel)
                }
                if (!secondaryLabel.isNullOrBlank() && onSecondaryClick != null) {
                    OutlinedButton(
                        onClick = onSecondaryClick,
                        enabled = !actionLoading
                    ) {
                        Text(secondaryLabel)
                    }
                }
            }
        }
    }
}
