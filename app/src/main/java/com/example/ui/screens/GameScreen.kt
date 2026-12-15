package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.DiceRollerView
import com.example.ui.components.InterstitialAdController
import com.example.ui.components.LudoBoardView
import com.example.ui.components.LudoSoundPlayer
import com.example.ui.components.PlayerHudCard
import com.example.ui.components.RulesSheet
import com.example.ui.components.WinnerPodiumDialog
import com.example.ui.components.findActivityForAd
import com.example.ui.theme.GoldBright
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopMidnight
import com.example.ui.theme.TabletopNavy
import com.example.viewmodel.LocalGameViewModel

@Composable
fun LocalGameScreen(
    viewModel: LocalGameViewModel,
    preferences: LudoPreferences,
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
        onExitConfirmed = onExitMatch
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
    extraHeaderBadge: String? = null
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivityForAd() }
    val haptic = LocalHapticFeedback.current
    val soundPlayer = remember { LudoSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    var showRules by remember { mutableStateOf(false) }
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
            soundPlayer.playWin(preferences.soundEffectsEnabled)
            if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (gameState.lastMove?.capturedTokens?.isNotEmpty() == true) {
            soundPlayer.playCapture(preferences.soundEffectsEnabled)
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
        Scaffold(
            containerColor = TabletopMidnight,
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(TabletopNavy, TabletopMidnight)
                    )
                )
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
                            onHopSound = { soundPlayer.playHop(preferences.soundEffectsEnabled) },
                            onHomeGoalSound = {
                                soundPlayer.playHomeGoal(preferences.soundEffectsEnabled)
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
                            onBackClick = {
                                if (gameState.isGameOver) onExitConfirmed() else showExitConfirm = true
                            },
                            onRulesClick = { showRules = true }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CornerHudRow(
                                gameState = gameState,
                                leftSlot = 1,
                                rightSlot = 2,
                                perspectiveColor = perspectiveColor,
                                canRollNow = canRollNow,
                                isDiceRolling = isDiceRolling,
                                onRollClick = {
                                    soundPlayer.playDiceRoll(preferences.soundEffectsEnabled)
                                    if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRollClick()
                                }
                            )
                            CornerHudRow(
                                gameState = gameState,
                                leftSlot = 0,
                                rightSlot = 3,
                                perspectiveColor = perspectiveColor,
                                canRollNow = canRollNow,
                                isDiceRolling = isDiceRolling,
                                onRollClick = {
                                    soundPlayer.playDiceRoll(preferences.soundEffectsEnabled)
                                    if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRollClick()
                                }
                            )
                        }

                        StatusBanner(message = gameState.statusMessage)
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
                        onBackClick = {
                            if (gameState.isGameOver) onExitConfirmed() else showExitConfirm = true
                        },
                        onRulesClick = { showRules = true }
                    )

                    // Top opponents row (Top-Left & Top-Right corners)
                    CornerHudRow(
                        gameState = gameState,
                        leftSlot = 1,
                        rightSlot = 2,
                        perspectiveColor = perspectiveColor,
                        canRollNow = canRollNow,
                        isDiceRolling = isDiceRolling,
                        onRollClick = {
                            soundPlayer.playDiceRoll(preferences.soundEffectsEnabled)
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
                            onHopSound = { soundPlayer.playHop(preferences.soundEffectsEnabled) },
                            onHomeGoalSound = {
                                soundPlayer.playHomeGoal(preferences.soundEffectsEnabled)
                                if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        )
                    }

                    // Bottom row (Bottom-Left main player & Bottom-Right side opponent)
                    CornerHudRow(
                        gameState = gameState,
                        leftSlot = 0,
                        rightSlot = 3,
                        perspectiveColor = perspectiveColor,
                        canRollNow = canRollNow,
                        isDiceRolling = isDiceRolling,
                        onRollClick = {
                            soundPlayer.playDiceRoll(preferences.soundEffectsEnabled)
                            if (preferences.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRollClick()
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    StatusBanner(message = gameState.statusMessage)
                }
            }
        }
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
    onBackClick: () -> Unit,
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

    val targetLeftWeight = when {
        leftPlayer != null && rightPlayer != null -> when {
            leftIsActive -> 1.72f
            rightIsActive -> 0.84f
            else -> 1f
        }
        leftPlayer != null -> 1.48f
        else -> 0.52f
    }
    val targetRightWeight = when {
        leftPlayer != null && rightPlayer != null -> when {
            rightIsActive -> 1.72f
            leftIsActive -> 0.84f
            else -> 1f
        }
        rightPlayer != null -> 1.48f
        else -> 0.52f
    }

    val leftWeight by animateFloatAsState(
        targetValue = targetLeftWeight,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "left_slot_weight"
    )
    val rightWeight by animateFloatAsState(
        targetValue = targetRightWeight,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "right_slot_weight"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isNarrowSidebar = maxWidth < 310.dp
        val diceWidth = if (isNarrowSidebar) 88.dp else 104.dp
        val diceHeight = if (isNarrowSidebar) 76.dp else 84.dp

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (leftPlayer != null) {
                val rankIdx = gameState.finishOrder.indexOf(leftPlayer.color)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(leftWeight)
                ) {
                    PlayerHudCard(
                        player = leftPlayer,
                        finishedCount = gameState.finishedCount(leftPlayer.color),
                        rank = if (rankIdx >= 0) rankIdx + 1 else null,
                        isActive = leftIsActive,
                        modifier = Modifier.weight(1f)
                    )
                    if (leftIsActive) {
                        DiceRollerView(
                            diceValue = gameState.diceValue,
                            activeColor = activeColor,
                            canRoll = canRollNow,
                            isRolling = isDiceRolling,
                            rollTrigger = gameState.turnNonce,
                            playerLabel = leftPlayer.name,
                            onRollClick = onRollClick,
                            compact = true,
                            compactWidth = diceWidth,
                            compactHeight = diceHeight
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(leftWeight))
            }

            if (rightPlayer != null) {
                val rankIdx = gameState.finishOrder.indexOf(rightPlayer.color)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(rightWeight)
                ) {
                    if (rightIsActive) {
                        DiceRollerView(
                            diceValue = gameState.diceValue,
                            activeColor = activeColor,
                            canRoll = canRollNow,
                            isRolling = isDiceRolling,
                            rollTrigger = gameState.turnNonce,
                            playerLabel = rightPlayer.name,
                            onRollClick = onRollClick,
                            compact = true,
                            compactWidth = diceWidth,
                            compactHeight = diceHeight
                        )
                    }
                    PlayerHudCard(
                        player = rightPlayer,
                        finishedCount = gameState.finishedCount(rightPlayer.color),
                        rank = if (rankIdx >= 0) rankIdx + 1 else null,
                        isActive = rightIsActive,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(rightWeight))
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
