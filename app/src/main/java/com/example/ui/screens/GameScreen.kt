package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.LudoPreferences
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoGameState
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.domain.ludo.TurnPhase
import com.example.ui.components.CornerPlayerDock
import com.example.ui.components.InterstitialAdController
import com.example.ui.components.LudoBoardView
import com.example.ui.components.LudoSoundPlayer
import com.example.ui.components.RulesSheet
import com.example.ui.components.SoundVolumeControlCard
import com.example.ui.components.WinnerPodiumDialog
import com.example.ui.components.findActivityForAd
import com.example.ui.theme.GoldBright
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight
import com.example.viewmodel.LocalGameViewModel

@Composable
fun LocalGameScreen(
    viewModel: LocalGameViewModel,
    preferences: LudoPreferences,
    onSoundEnabledChange: (Boolean) -> Unit = {},
    onSoundVolumeChange: (Float) -> Unit = {},
    onHapticsChange: (Boolean) -> Unit = {},
    onExitMatch: () -> Unit
) {
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val isDiceRolling by viewModel.isDiceRolling.collectAsStateWithLifecycle()
    val legalTokenIndices by viewModel.legalTokenIndices.collectAsStateWithLifecycle()

    val state = gameState
    if (state == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(TabletopMidnight)
        ) {
            Text("Preparing tabletop...", color = Color.White)
        }
        return
    }

    val isHumanTurn = state.activePlayer.type == PlayerType.HUMAN
    val perspectiveColor = remember(state.players) {
        state.players.firstOrNull { it.type == PlayerType.HUMAN }?.color
            ?: state.players.first().color
    }
    LudoArenaScaffold(
        title = if (state.players.any { it.type == PlayerType.AI }) "Solo vs AI" else "Pass & Play",
        gameState = state,
        perspectiveColor = perspectiveColor,
        legalTokenIndices = legalTokenIndices,
        isDiceRolling = isDiceRolling,
        canLocalUserAct = isHumanTurn,
        preferences = preferences,
        showRematch = true,
        onRollClick = viewModel::rollDice,
        onTokenClick = viewModel::selectToken,
        onPlayAgain = viewModel::rematch,
        onExitConfirmed = onExitMatch,
        onSoundEnabledChange = onSoundEnabledChange,
        onSoundVolumeChange = onSoundVolumeChange,
        onHapticsChange = onHapticsChange
    )
}

@Composable
fun LudoArenaScaffold(
    title: String,
    gameState: LudoGameState,
    legalTokenIndices: Set<Int>,
    isDiceRolling: Boolean,
    canLocalUserAct: Boolean,
    preferences: LudoPreferences,
    showRematch: Boolean,
    onRollClick: () -> Unit,
    onTokenClick: (Int) -> Unit,
    onPlayAgain: () -> Unit,
    onExitConfirmed: () -> Unit,
    perspectiveColor: LudoColor = LudoColor.BLUE,
    extraHeaderBadge: String? = null,
    onSoundEnabledChange: (Boolean) -> Unit = {},
    onSoundVolumeChange: (Float) -> Unit = {},
    onHapticsChange: (Boolean) -> Unit = {},
    bottomControlsSlot: (@Composable () -> Unit)? = null,
    overlaySlot: (@Composable BoxScope.() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivityForAd() }
    val haptic = LocalHapticFeedback.current
    val soundPlayer = remember { LudoSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    var showRules by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var winnerDismissed by remember(gameState.turnNonce, gameState.isGameOver) { mutableStateOf(false) }

    LaunchedEffect(gameState.isGameOver) {
        InterstitialAdController.preload(context)
    }

    BackHandler(enabled = !gameState.isGameOver) {
        showExitConfirm = true
    }
    BackHandler(enabled = gameState.isGameOver && winnerDismissed) {
        // Transitioning back to lobby or starting rematch
    }

    // Tactile feedback on roll, capture, win
    LaunchedEffect(gameState.turnNonce) {
        if (gameState.isGameOver) {
            soundPlayer.playWin(preferences.soundEffectsEnabled, preferences.soundVolume)
            if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (gameState.lastMove?.capturedTokens?.isNotEmpty() == true) {
            soundPlayer.playCapture(preferences.soundEffectsEnabled, preferences.soundVolume)
            if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val canRollNow = canLocalUserAct && gameState.turnPhase == TurnPhase.ROLL && !isDiceRolling
    val canMoveNow = canLocalUserAct && gameState.turnPhase == TurnPhase.MOVE && !isDiceRolling

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TabletopMidnight)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_arena_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF04142E).copy(alpha = 0.24f),
                            Color.Transparent,
                            Color(0xFF04142E).copy(alpha = 0.36f)
                        )
                    )
                )
        )
        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isLandscapeOrWide = maxWidth > maxHeight && maxWidth >= 600.dp

            if (isLandscapeOrWide) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        LudoBoardView(
                            gameState = gameState,
                            perspectiveColor = perspectiveColor,
                            legalTokenIndices = legalTokenIndices,
                            isInteractionEnabled = canMoveNow,
                            onTokenClick = { idx ->
                                if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTokenClick(idx)
                            },
                            onHopSound = { soundPlayer.playHop(preferences.soundEffectsEnabled, preferences.soundVolume) },
                            onHomeGoalSound = {
                                soundPlayer.playHomeGoal(preferences.soundEffectsEnabled, preferences.soundVolume)
                                if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            modifier = Modifier.padding(4.dp)
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .widthIn(min = 280.dp, max = 360.dp)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp)
                    ) {
                        ArenaTopBar(
                            title = title,
                            extraBadge = extraHeaderBadge,
                            isAudioActive = preferences.soundEffectsEnabled && preferences.soundVolume > 0.01f,
                            onBackClick = {
                                if (gameState.isGameOver) onExitConfirmed() else showExitConfirm = true
                            },
                            onAudioClick = { showAudioDialog = true },
                            onRulesClick = { showRules = true }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CornerHudRow(
                                gameState = gameState,
                                leftSlot = 1,
                                rightSlot = 2,
                                isTopRow = true,
                                perspectiveColor = perspectiveColor,
                                canRollNow = canRollNow,
                                isDiceRolling = isDiceRolling,
                                onRollClick = {
                                    soundPlayer.playDiceRoll(preferences.soundEffectsEnabled, preferences.soundVolume)
                                    if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRollClick()
                                }
                            )
                            CornerHudRow(
                                gameState = gameState,
                                leftSlot = 0,
                                rightSlot = 3,
                                isTopRow = false,
                                perspectiveColor = perspectiveColor,
                                canRollNow = canRollNow,
                                isDiceRolling = isDiceRolling,
                                onRollClick = {
                                    soundPlayer.playDiceRoll(preferences.soundEffectsEnabled, preferences.soundVolume)
                                    if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRollClick()
                                }
                            )
                        }

                        StatusBanner(message = gameState.statusMessage)

                        if (bottomControlsSlot != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            bottomControlsSlot()
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .align(Alignment.Center)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    ArenaTopBar(
                        title = title,
                        extraBadge = extraHeaderBadge,
                        isAudioActive = preferences.soundEffectsEnabled && preferences.soundVolume > 0.01f,
                        onBackClick = {
                            if (gameState.isGameOver) onExitConfirmed() else showExitConfirm = true
                        },
                        onAudioClick = { showAudioDialog = true },
                        onRulesClick = { showRules = true }
                    )

                    // Top opponents row (Top-Left & Top-Right corners)
                    CornerHudRow(
                        gameState = gameState,
                        leftSlot = 1,
                        rightSlot = 2,
                        isTopRow = true,
                        perspectiveColor = perspectiveColor,
                        canRollNow = canRollNow,
                        isDiceRolling = isDiceRolling,
                        onRollClick = {
                            soundPlayer.playDiceRoll(preferences.soundEffectsEnabled, preferences.soundVolume)
                            if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRollClick()
                        }
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        LudoBoardView(
                            gameState = gameState,
                            perspectiveColor = perspectiveColor,
                            legalTokenIndices = legalTokenIndices,
                            isInteractionEnabled = canMoveNow,
                            onTokenClick = { idx ->
                                if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTokenClick(idx)
                            },
                            onHopSound = { soundPlayer.playHop(preferences.soundEffectsEnabled, preferences.soundVolume) },
                            onHomeGoalSound = {
                                soundPlayer.playHomeGoal(preferences.soundEffectsEnabled, preferences.soundVolume)
                                if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        )
                    }

                    // Bottom row (Bottom-Left main player & Bottom-Right side opponent)
                    CornerHudRow(
                        gameState = gameState,
                        leftSlot = 0,
                        rightSlot = 3,
                        isTopRow = false,
                        perspectiveColor = perspectiveColor,
                        canRollNow = canRollNow,
                        isDiceRolling = isDiceRolling,
                        onRollClick = {
                            soundPlayer.playDiceRoll(preferences.soundEffectsEnabled, preferences.soundVolume)
                            if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRollClick()
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    StatusBanner(message = gameState.statusMessage)

                    if (bottomControlsSlot != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        bottomControlsSlot()
                    }
                }
            }
        }
    }

        if (overlaySlot != null) {
            overlaySlot()
        }

        if (gameState.isGameOver && !winnerDismissed) {
            WinnerPodiumDialog(
                gameState = gameState,
                showPlayAgain = showRematch,
                onPlayAgain = {
                    winnerDismissed = true
                    InterstitialAdController.showIfReady(activity, onPlayAgain)
                },
                onExitToLobby = {
                    winnerDismissed = true
                    InterstitialAdController.showIfReady(activity, onExitConfirmed)
                }
            )
        }
    }

    if (showRules) {
        RulesSheet(onDismiss = { showRules = false })
    }

    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            containerColor = TabletopElevated,
            title = {
                Text(
                    text = "Audio & Feel",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sound Effects",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = preferences.soundEffectsEnabled,
                            onCheckedChange = onSoundEnabledChange
                        )
                    }
                    SoundVolumeControlCard(
                        soundEnabled = preferences.soundEffectsEnabled,
                        volume = preferences.soundVolume,
                        onVolumeChange = onSoundVolumeChange,
                        onPreviewSound = { vol -> soundPlayer.playDiceRoll(true, vol) }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tactile Haptics",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = preferences.hapticsEnabled,
                            onCheckedChange = onHapticsChange
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioDialog = false }) {
                    Text("Done", color = GoldBright, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = TabletopCard,
            title = { Text("Leave Match?", color = Color.White) },
            text = {
                Text(
                    "Your current match progress will be paused or forfeited if you exit to the lobby.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitConfirm = false
                        InterstitialAdController.showIfReady(activity, onExitConfirmed)
                    }
                ) {
                    Text("Leave", color = GoldBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Stay")
                }
            }
        )
    }
}

@Composable
private fun ArenaTopBar(
    title: String,
    extraBadge: String?,
    isAudioActive: Boolean,
    onBackClick: () -> Unit,
    onAudioClick: () -> Unit,
    onRulesClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("game_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back_cd),
                tint = Color.White
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        if (!extraBadge.isNullOrBlank()) {
            Surface(
                color = TabletopCard,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    text = extraBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldBright,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        IconButton(
            onClick = onAudioClick,
            modifier = Modifier.testTag("game_audio_button")
        ) {
            Icon(
                imageVector = if (isAudioActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = stringResource(R.string.sound_settings_cd),
                tint = if (isAudioActive) GoldBright else Color.White.copy(alpha = 0.72f)
            )
        }
        IconButton(onClick = onRulesClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = stringResource(R.string.rules_button_cd),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun CornerHudRow(
    gameState: LudoGameState,
    leftSlot: Int,
    rightSlot: Int,
    isTopRow: Boolean,
    perspectiveColor: LudoColor,
    canRollNow: Boolean,
    isDiceRolling: Boolean,
    onRollClick: () -> Unit
) {
    val activeColor = gameState.activePlayer.color
    val playersBySlot = remember(gameState.players, perspectiveColor) {
        gameState.players.associateBy { player ->
            (player.color.houseOrdinal - perspectiveColor.houseOrdinal + 4) % 4
        }
    }
    val leftPlayer: PlayerConfig? = playersBySlot[leftSlot]
    val rightPlayer: PlayerConfig? = playersBySlot[rightSlot]

    if (leftPlayer == null && rightPlayer == null) return

    val leftIsActive = leftPlayer != null && !gameState.isGameOver && leftPlayer.color == activeColor
    val rightIsActive = rightPlayer != null && !gameState.isGameOver && rightPlayer.color == activeColor

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isNarrow = maxWidth < 330.dp
        val diceWidth = if (isNarrow) 60.dp else 72.dp
        val diceHeight = if (isNarrow) 56.dp else 64.dp

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (leftPlayer != null) {
                val rankIdx = gameState.finishOrder.indexOf(leftPlayer.color)
                CornerPlayerDock(
                    player = leftPlayer,
                    finishedCount = gameState.finishedCount(leftPlayer.color),
                    rank = if (rankIdx >= 0) rankIdx + 1 else null,
                    isActive = leftIsActive,
                    isRightSide = false,
                    isTopRow = isTopRow,
                    diceValue = gameState.diceValue,
                    canRoll = leftIsActive && canRollNow,
                    isDiceRolling = leftIsActive && isDiceRolling,
                    rollTrigger = gameState.turnNonce,
                    onRollClick = onRollClick,
                    diceWidth = diceWidth,
                    diceHeight = diceHeight,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            if (rightPlayer != null) {
                val rankIdx = gameState.finishOrder.indexOf(rightPlayer.color)
                CornerPlayerDock(
                    player = rightPlayer,
                    finishedCount = gameState.finishedCount(rightPlayer.color),
                    rank = if (rankIdx >= 0) rankIdx + 1 else null,
                    isActive = rightIsActive,
                    isRightSide = true,
                    isTopRow = isTopRow,
                    diceValue = gameState.diceValue,
                    canRoll = rightIsActive && canRollNow,
                    isDiceRolling = rightIsActive && isDiceRolling,
                    rollTrigger = gameState.turnNonce,
                    onRollClick = onRollClick,
                    diceWidth = diceWidth,
                    diceHeight = diceHeight,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatusBanner(message: String) {
    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
