package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firebase.OnlineRoom
import com.example.ui.components.AdMobBannerBar
import com.example.ui.components.MyRoomsAndRequestsTab
import com.example.ui.components.OnlinePlayersCard
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight
import com.example.viewmodel.HomeViewModel
import com.example.viewmodel.UiState

@Composable
fun OnlineLobbyScreen(
    homeViewModel: HomeViewModel,
    currentUserId: String?,
    showBannerAd: Boolean = true,
    onBack: () -> Unit,
    onEnterRoom: (String) -> Unit
) {
    val myRoomsState by homeViewModel.myRooms.collectAsStateWithLifecycle()
    val publicRoomsState by homeViewModel.publicRooms.collectAsStateWithLifecycle()
    val onlinePlayers by homeViewModel.onlinePlayers.collectAsStateWithLifecycle()
    val incomingInvites by homeViewModel.incomingInvites.collectAsStateWithLifecycle()
    val outgoingInvites by homeViewModel.outgoingInvites.collectAsStateWithLifecycle()
    val isBusy by homeViewModel.lobbyBusy.collectAsStateWithLifecycle()
    val lobbyError by homeViewModel.lobbyError.collectAsStateWithLifecycle()
    val inviteNotice by homeViewModel.inviteNotice.collectAsStateWithLifecycle()

    val myRooms = (myRoomsState as? UiState.Success)?.data.orEmpty()
    val activeOrWaitingCount = remember(myRooms) {
        myRooms.count { it.status == "playing" || it.status == "waiting" }
    }
    val roomsBadgeCount = activeOrWaitingCount + incomingInvites.size + outgoingInvites.size

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var maxPlayers by remember { mutableIntStateOf(4) }
    var publicRoom by remember { mutableStateOf(true) }
    var roomCodeInput by remember { mutableStateOf("") }

    Scaffold(
        containerColor = TabletopMidnight,
        bottomBar = {
            if (showBannerAd) {
                AdMobBannerBar()
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("online_lobby_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Online Multiplayer",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Clean 2-tab switcher separating the main Lobby from Your Rooms & Requests
                LobbySegmentedTabBar(
                    selectedTab = selectedTab,
                    roomsBadgeCount = roomsBadgeCount,
                    onSelectTab = { selectedTab = it }
                )

                if (lobbyError != null) {
                    Surface(
                        color = LudoRed.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = lobbyError ?: "",
                            color = Color(0xFFFFB4AB),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!inviteNotice.isNullOrBlank()) {
                    Surface(
                        color = LudoGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = inviteNotice ?: "",
                            color = Color(0xFF6EE7B7),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (selectedTab == 0) {
                    // Compact shortcut banner when the player has active rooms or pending requests
                    if (roomsBadgeCount > 0) {
                        Surface(
                            color = TabletopElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, GoldPrimary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedTab = 1 }
                                .testTag("open_my_rooms_shortcut")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.rooms_shortcut_label, roomsBadgeCount),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(R.string.rooms_shortcut_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Live Online Players & 1-Tap Match Requests
                    OnlinePlayersCard(
                        onlinePlayers = onlinePlayers,
                        currentUserId = currentUserId,
                        outgoingInvites = outgoingInvites,
                        isBusy = isBusy,
                        onInvitePlayer = { target ->
                            homeViewModel.createRoomAndInvite(
                                targetPlayer = target,
                                maxPlayers = maxPlayers,
                                publicRoom = publicRoom,
                                onRoomCreated = onEnterRoom
                            )
                        }
                    )

                    // Create Room Card
                    Surface(
                        color = TabletopElevated,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldPrimary.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Host a New Room",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4).forEach { count ->
                                    FilterChip(
                                        selected = maxPlayers == count,
                                        onClick = { maxPlayers = count },
                                        label = { Text("$count Players") }
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = if (publicRoom) Icons.Default.Public else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (publicRoom) LudoGreen else GoldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (publicRoom) "Public Table" else "Private Room",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (publicRoom) "Visible in Open Tables below" else "Joinable only via 6-char code",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = publicRoom, onCheckedChange = { publicRoom = it })
                            }
                            Button(
                                onClick = {
                                    homeViewModel.createOnlineRoom(maxPlayers, publicRoom, onEnterRoom)
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = TabletopMidnight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("create_online_room_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = TabletopMidnight
                                    )
                                } else {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Create Room", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Join by Code Card
                    Surface(
                        color = TabletopCard,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Join with Room Code",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { input ->
                                        roomCodeInput = input.uppercase().filter { it.isLetterOrDigit() }.take(12)
                                        homeViewModel.clearLobbyError()
                                    },
                                    placeholder = { Text("e.g. AB3K9P") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("room_code_input")
                                )
                                Button(
                                    onClick = { homeViewModel.joinOnlineRoom(roomCodeInput, onEnterRoom) },
                                    enabled = !isBusy && roomCodeInput.length >= 4,
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("join_room_code_button")
                                ) {
                                    Icon(Icons.Default.GroupAdd, contentDescription = "Join Room")
                                }
                            }
                        }
                    }

                    // Open Public Tables
                    Text(
                        text = "Open Public Tables",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )

                    when (val pub = publicRoomsState) {
                        is UiState.Loading -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            ) {
                                CircularProgressIndicator(color = GoldPrimary)
                            }
                        }
                        is UiState.Error -> {
                            Text(
                                text = pub.message,
                                color = Color(0xFFFFB4AB),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is UiState.Success -> {
                            if (pub.data.isEmpty()) {
                                Surface(
                                    color = TabletopCard,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No open public tables right now. Host a room above to invite players!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                pub.data.forEach { room ->
                                    RoomListItem(
                                        room = room,
                                        actionLabel = stringResource(R.string.room_action_join),
                                        onClick = { homeViewModel.joinOnlineRoom(room.id, onEnterRoom) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    MyRoomsAndRequestsTab(
                        myRooms = myRooms,
                        incomingInvites = incomingInvites,
                        outgoingInvites = outgoingInvites,
                        currentUserId = currentUserId,
                        isBusy = isBusy,
                        onEnterRoom = onEnterRoom,
                        onAcceptInvite = { invite ->
                            homeViewModel.acceptMatchInvite(invite, onEnterRoom)
                        },
                        onDeclineInvite = homeViewModel::declineMatchInvite,
                        onCancelOutgoingInvite = homeViewModel::cancelSentInvite,
                        onDeleteRoom = homeViewModel::deleteRoom,
                        onLeaveWaitingRoom = homeViewModel::leaveWaitingRoom
                    )
                }
            }
        }
    }
}

@Composable
private fun LobbySegmentedTabBar(
    selectedTab: Int,
    roomsBadgeCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            LobbyTabButton(
                label = stringResource(R.string.lobby_tab_play),
                badgeCount = 0,
                selected = selectedTab == 0,
                tag = "online_tab_lobby",
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f)
            )
            LobbyTabButton(
                label = stringResource(R.string.lobby_tab_rooms_requests),
                badgeCount = roomsBadgeCount,
                selected = selectedTab == 1,
                tag = "online_tab_rooms_requests",
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}

@Composable
private fun LobbyTabButton(
    label: String,
    badgeCount: Int,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) GoldPrimary else Color.Transparent
    val fgColor = if (selected) TabletopMidnight else Color.White.copy(alpha = 0.78f)
    val badgeBg = if (selected) TabletopMidnight.copy(alpha = 0.16f) else GoldPrimary.copy(alpha = 0.22f)
    val badgeFg = if (selected) TabletopMidnight else GoldBright

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeCount > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeFg
                )
            }
        }
    }
}

@Composable
private fun RoomListItem(
    room: OnlineRoom,
    actionLabel: String,
    onClick: () -> Unit
) {
    Surface(
        color = TabletopElevated,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Room ${room.id}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldBright
                )
                Text(
                    text = "${room.memberUids.size}/${room.maxPlayers} players • Host: ${room.playerNames.firstOrNull() ?: "Player"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = GoldPrimary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldBright,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
