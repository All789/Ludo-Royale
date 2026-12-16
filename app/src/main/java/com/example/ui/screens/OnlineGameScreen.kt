package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firebase.MatchInvite
import com.example.data.firebase.OnlinePresence
import com.example.data.firebase.OnlineRoom
import com.example.data.firebase.VoicePeer
import com.example.data.local.LudoPreferences
import com.example.data.voice.VoiceEngineState
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.TurnPhase
import com.example.ui.components.FloatingChatBubbleBanner
import com.example.ui.components.InviteMorePlayersDialog
import com.example.ui.components.OnlineChatDialog
import com.example.ui.components.OnlineVoiceAndChatBar
import com.example.ui.components.primaryColor
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight
import com.example.viewmodel.OnlineGameViewModel
import com.example.viewmodel.UiState

@Composable
fun OnlineGameScreen(
    viewModel: OnlineGameViewModel,
    currentUserId: String,
    preferences: LudoPreferences,
    onlinePlayers: List<OnlinePresence> = emptyList(),
    outgoingInvites: List<MatchInvite> = emptyList(),
    onInvitePlayerToRoom: (OnlinePresence, String, Int) -> Unit = { _, _, _ -> },
    onSoundEnabledChange: (Boolean) -> Unit = {},
    onSoundVolumeChange: (Float) -> Unit = {},
    onHapticsChange: (Boolean) -> Unit = {},
    onExitRoom: () -> Unit
) {
    val context = LocalContext.current
    val roomUiState by viewModel.roomState.collectAsStateWithLifecycle()
    val isDiceRolling by viewModel.isDiceRolling.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voicePeers by viewModel.voicePeers.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val latestToastChat by viewModel.latestToastChat.collectAsStateWithLifecycle()

    var showChatDialog by remember { mutableStateOf(false) }
    var micPermissionDenied by remember { mutableStateOf(false) }
    var pendingVoiceRoom by remember { mutableStateOf<OnlineRoom?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDenied = false
            pendingVoiceRoom?.let { room ->
                viewModel.joinVoiceChat(room)
            }
        } else {
            micPermissionDenied = true
        }
        pendingVoiceRoom = null
    }

    val handleToggleVoiceJoin: (OnlineRoom) -> Unit = { room ->
        if (voiceState.isActive) {
            viewModel.leaveVoiceChat()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                micPermissionDenied = false
                viewModel.joinVoiceChat(room)
            } else {
                pendingVoiceRoom = room
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    when (val state = roomUiState) {
        is UiState.Loading -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(TabletopMidnight)
            ) {
                CircularProgressIndicator(color = GoldPrimary)
            }
        }
        is UiState.Error -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(TabletopMidnight)
                    .padding(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.message,
                        color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onExitRoom) {
                        Text("Back to Lobby")
                    }
                }
            }
        }
        is UiState.Success -> {
            val room = state.data
            if (room == null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(TabletopMidnight)
                        .padding(24.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "This room was closed by the host.",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onExitRoom) {
                            Text("Back to Lobby")
                        }
                    }
                }
            } else if (room.status == "waiting") {
                WaitingRoomLobby(
                    room = room,
                    currentUserId = currentUserId,
                    voiceState = voiceState,
                    voicePeers = voicePeers,
                    onlinePlayers = onlinePlayers,
                    outgoingInvites = outgoingInvites,
                    micPermissionDenied = micPermissionDenied,
                    errorText = actionError,
                    onInvitePlayer = { target ->
                        onInvitePlayerToRoom(target, room.id, room.maxPlayers.toInt())
                    },
                    onToggleVoiceJoin = { handleToggleVoiceJoin(room) },
                    onToggleMute = { viewModel.toggleMicMute(room) },
                    onToggleSpeaker = viewModel::toggleSpeakerphone,
                    onOpenChat = { showChatDialog = true },
                    onSendQuickEmoji = { emoji -> viewModel.sendChatMessage(room, emoji, true) },
                    onStartMatch = { viewModel.startRoom(room) },
                    onLeaveRoom = { viewModel.leaveWaitingRoom(onExitRoom) },
                    onBack = {
                        viewModel.leaveVoiceChat()
                        onExitRoom()
                    }
                )
            } else {
                val domainState = remember(room) { room.toLudoGameState() }
                val myColor = remember(domainState, currentUserId) {
                    domainState.players.firstOrNull { it.uid == currentUserId }?.color
                        ?: domainState.players.first().color
                }
                val isMyTurn = domainState.activePlayer.uid == currentUserId
                val legalIndices = remember(domainState, isMyTurn) {
                    if (isMyTurn && domainState.turnPhase == TurnPhase.MOVE) {
                        LudoEngine.getLegalMoves(domainState, domainState.diceValue)
                            .map { it.tokenIndex }
                            .toSet()
                    } else emptySet()
                }

                LudoArenaScaffold(
                    title = "Online Match",
                    extraHeaderBadge = "Room ${room.id}",
                    gameState = domainState,
                    perspectiveColor = myColor,
                    legalTokenIndices = legalIndices,
                    isDiceRolling = isDiceRolling,
                    canLocalUserAct = isMyTurn,
                    preferences = preferences,
                    showRematch = false,
                    onRollClick = { viewModel.rollDice(room) },
                    onTokenClick = { tokenIdx -> viewModel.selectToken(room, tokenIdx) },
                    onPlayAgain = {},
                    onExitConfirmed = {
                        viewModel.leaveVoiceChat()
                        onExitRoom()
                    },
                    onSoundEnabledChange = onSoundEnabledChange,
                    onSoundVolumeChange = onSoundVolumeChange,
                    onHapticsChange = onHapticsChange,
                    bottomControlsSlot = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (micPermissionDenied) {
                                Text(
                                    text = stringResource(R.string.voice_permission_denied),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFB4AB),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                            OnlineVoiceAndChatBar(
                                voiceState = voiceState,
                                voicePeers = voicePeers,
                                currentUserId = currentUserId,
                                isFinished = room.status == "finished",
                                onToggleVoiceJoin = { handleToggleVoiceJoin(room) },
                                onToggleMute = { viewModel.toggleMicMute(room) },
                                onToggleSpeaker = viewModel::toggleSpeakerphone,
                                onOpenChat = { showChatDialog = true },
                                onSendQuickEmoji = { emoji ->
                                    viewModel.sendChatMessage(room, emoji, true)
                                }
                            )
                        }
                    },
                    overlaySlot = {
                        FloatingChatBubbleBanner(
                            message = latestToastChat,
                            onDismiss = viewModel::dismissToastChat,
                            onOpenChat = { showChatDialog = true },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                        )
                    }
                )
            }

            if (showChatDialog && room != null) {
                OnlineChatDialog(
                    messages = chatMessages,
                    currentUserId = currentUserId,
                    onSendMessage = { text, isQuick ->
                        viewModel.sendChatMessage(room, text, isQuick)
                    },
                    onDismiss = { showChatDialog = false }
                )
            }
        }
    }
}

@Composable
private fun WaitingRoomLobby(
    room: OnlineRoom,
    currentUserId: String,
    voiceState: VoiceEngineState,
    voicePeers: List<VoicePeer>,
    onlinePlayers: List<OnlinePresence>,
    outgoingInvites: List<MatchInvite>,
    micPermissionDenied: Boolean,
    errorText: String?,
    onInvitePlayer: (OnlinePresence) -> Unit,
    onToggleVoiceJoin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onOpenChat: () -> Unit,
    onSendQuickEmoji: (String) -> Unit,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    val isHost = room.hostUid == currentUserId
    val voiceByUid = remember(voicePeers) {
        voicePeers.filter { it.voiceJoined }.associateBy { it.uid }
    }
    val invitableCount = remember(onlinePlayers, room.memberUids, currentUserId) {
        onlinePlayers.count { it.userId != currentUserId && it.userId !in room.memberUids }
    }

    Scaffold(
        containerColor = TabletopMidnight,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Waiting Lobby",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Room Code Card
                Surface(
                    color = TabletopElevated,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, GoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SHARE ROOM CODE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = room.id,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = GoldBright
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(room.id))
                                copied = true
                            },
                            modifier = Modifier.testTag("copy_room_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy room code",
                                tint = GoldBright
                            )
                        }
                    }
                }
                if (copied) {
                    Text(
                        text = "Room code ${room.id} copied!",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldBright
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFFB4AB)
                    )
                }
                if (micPermissionDenied) {
                    Text(
                        text = stringResource(R.string.voice_permission_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFB4AB)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Players (${room.memberUids.size}/${room.maxPlayers})",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    if (room.memberUids.size < room.maxPlayers.toInt()) {
                        TextButton(
                            onClick = { showInviteDialog = true },
                            modifier = Modifier.testTag("waiting_room_invite_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.invite_more_players, invitableCount),
                                color = GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (seatIdx in 0 until room.maxPlayers.toInt()) {
                        val occupied = seatIdx < room.memberUids.size
                        if (occupied) {
                            val name = room.playerNames.getOrElse(seatIdx) { "Player" }
                            val color = LudoColor.fromNameOrNull(room.playerColors.getOrElse(seatIdx) { "RED" })
                                ?: LudoColor.RED
                            val seatUid = room.memberUids[seatIdx]
                            val voicePeer = voiceByUid[seatUid]
                            Surface(
                                color = TabletopCard,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(color.primaryColor())
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (voicePeer != null) {
                                        Icon(
                                            imageVector = if (voicePeer.micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                            contentDescription = null,
                                            tint = if (voicePeer.micMuted) Color(0xFFFCA5A5) else Color(0xFF34D399),
                                            modifier = Modifier
                                                .padding(end = 8.dp)
                                                .size(18.dp)
                                        )
                                    }
                                    if (seatUid == room.hostUid) {
                                        Text(
                                            text = "HOST",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = GoldBright,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                color = TabletopCard.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Waiting for player...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                OnlineVoiceAndChatBar(
                    voiceState = voiceState,
                    voicePeers = voicePeers,
                    currentUserId = currentUserId,
                    isFinished = false,
                    onToggleVoiceJoin = onToggleVoiceJoin,
                    onToggleMute = onToggleMute,
                    onToggleSpeaker = onToggleSpeaker,
                    onOpenChat = onOpenChat,
                    onSendQuickEmoji = onSendQuickEmoji
                )

                Spacer(modifier = Modifier.weight(1f))

                if (isHost) {
                    Button(
                        onClick = onStartMatch,
                        enabled = room.memberUids.size >= 2,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = TabletopMidnight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_online_match_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (room.memberUids.size >= 2) "Start Match" else "Need at least 2 players",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onLeaveRoom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("leave_waiting_room_button")
                ) {
                    Text(if (isHost) "Close Room" else "Leave Lobby")
                }
            }
        }
    }

    if (showInviteDialog) {
        InviteMorePlayersDialog(
            onlinePlayers = onlinePlayers,
            roomMemberUids = room.memberUids,
            outgoingInvites = outgoingInvites,
            roomId = room.id,
            currentUserId = currentUserId,
            onInvitePlayer = onInvitePlayer,
            onDismiss = { showInviteDialog = false }
        )
    }
}
