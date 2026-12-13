package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firebase.OnlineRoom
import com.example.data.local.LudoPreferences
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.TurnPhase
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
    onExitRoom: () -> Unit
) {
    val roomUiState by viewModel.roomState.collectAsStateWithLifecycle()
    val isDiceRolling by viewModel.isDiceRolling.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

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
                    errorText = actionError,
                    onStartMatch = { viewModel.startRoom(room) },
                    onLeaveRoom = { viewModel.leaveWaitingRoom(onExitRoom) },
                    onBack = onExitRoom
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
                    onExitConfirmed = onExitRoom
                )
            }
        }
    }
}

@Composable
private fun WaitingRoomLobby(
    room: OnlineRoom,
    currentUserId: String,
    errorText: String?,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    val isHost = room.hostUid == currentUserId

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
                verticalArrangement = Arrangement.spacedBy(16.dp),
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

                Text(
                    text = "Players (${room.memberUids.size}/${room.maxPlayers})",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (seatIdx in 0 until room.maxPlayers.toInt()) {
                        val occupied = seatIdx < room.memberUids.size
                        if (occupied) {
                            val name = room.playerNames.getOrElse(seatIdx) { "Player" }
                            val color = LudoColor.fromNameOrNull(room.playerColors.getOrElse(seatIdx) { "RED" })
                                ?: LudoColor.RED
                            val seatUid = room.memberUids[seatIdx]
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
}
