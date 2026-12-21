package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ludo.LudoGameState
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val xFraction: Float,
    val initialYFraction: Float,
    val speedY: Float,
    val swayAmplitude: Float,
    val swayFreq: Float,
    val phase: Float,
    val sizeDp: Float,
    val aspect: Float,
    val spinSpeed: Float,
    val isCircle: Boolean,
    val color: Color
)

@Composable
fun WinnerPodiumDialog(
    gameState: LudoGameState,
    showPlayAgain: Boolean,
    onPlayAgain: () -> Unit,
    onExitToLobby: () -> Unit
) {
    val orderedPlayers = remember(gameState.finishOrder, gameState.players) {
        gameState.finishOrder.mapNotNull { color ->
            gameState.players.firstOrNull { it.color == color }
        }
    }
    val champion = orderedPlayers.firstOrNull() ?: gameState.activePlayer

    var actionDispatched by remember(gameState.turnNonce) { mutableStateOf(false) }

    BackHandler(enabled = !actionDispatched) {
        actionDispatched = true
        onExitToLobby()
    }

    val cardScale = remember { Animatable(0.76f) }
    val cardAlpha = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            cardAlpha.animateTo(1f, tween(260))
        }
        launch {
            cardScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            burstProgress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "winner_celebration")
    val confettiTimeSeconds by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 100_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_time"
    )
    val trophyFloat by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "trophy_float"
    )
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val haloRotate by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_rotate"
    )

    val confettiParticles = remember {
        val palette = listOf(GoldBright, GoldPrimary, LudoRed, LudoGreen, LudoBlue, LudoYellow, Color.White)
        val rng = Random(2026)
        List(72) { idx ->
            ConfettiParticle(
                xFraction = rng.nextFloat(),
                initialYFraction = rng.nextFloat() * -1.1f,
                speedY = 0.18f + rng.nextFloat() * 0.24f,
                swayAmplitude = 12f + rng.nextFloat() * 24f,
                swayFreq = 1.5f + rng.nextFloat() * 2.5f,
                phase = rng.nextFloat() * 6.28f,
                sizeDp = 5f + rng.nextFloat() * 7f,
                aspect = 0.5f + rng.nextFloat() * 0.8f,
                spinSpeed = (if (idx % 2 == 0) 1 else -1) * (90f + rng.nextFloat() * 190f),
                isCircle = idx % 5 == 0,
                color = palette[idx % palette.size]
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(TabletopMidnight.copy(alpha = 0.84f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Full-screen celebratory confetti + initial firework burst
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = confettiTimeSeconds
            val w = size.width
            val h = size.height

            // Radial golden starburst when victory overlay opens
            if (burstProgress.value < 1f) {
                val bp = burstProgress.value
                val burstRadius = (size.minDimension * 0.55f) * bp
                val burstAlpha = (1f - bp).coerceIn(0f, 1f) * 0.75f
                val center = Offset(w / 2f, h / 2f)
                for (ray in 0 until 18) {
                    val angle = (ray * 20.0) * Math.PI / 180.0
                    val px = center.x + (cos(angle) * burstRadius).toFloat()
                    val py = center.y + (sin(angle) * burstRadius).toFloat()
                    drawCircle(
                        color = if (ray % 2 == 0) GoldBright.copy(alpha = burstAlpha) else Color.White.copy(alpha = burstAlpha),
                        radius = (6.dp.toPx() * (1f - bp * 0.5f)).coerceAtLeast(1.5f),
                        center = Offset(px, py)
                    )
                }
            }

            // Continuous tumbling confetti ribbons
            confettiParticles.forEach { p ->
                val raw = p.initialYFraction + t * p.speedY
                val wrapped = if (raw < 0f) raw else ((raw % 1.25f) - 0.12f)
                val py = wrapped * h
                val px = p.xFraction * w + sin(t * p.swayFreq + p.phase) * p.swayAmplitude.dp.toPx() * 0.15f
                val sizePx = p.sizeDp.dp.toPx()

                if (py in -40f..(h + 40f)) {
                    if (p.isCircle) {
                        drawCircle(
                            color = p.color.copy(alpha = 0.9f),
                            radius = sizePx * 0.45f,
                            center = Offset(px, py)
                        )
                    } else {
                        val tumble = (cos(t * 3.2f + p.phase) * 0.65f + 0.35f).coerceIn(0.25f, 1f)
                        rotate(degrees = t * p.spinSpeed, pivot = Offset(px, py)) {
                            drawRect(
                                color = p.color.copy(alpha = 0.92f),
                                topLeft = Offset(px - sizePx / 2f, py - (sizePx * p.aspect * tumble) / 2f),
                                size = Size(sizePx, sizePx * p.aspect * tumble)
                            )
                        }
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp)
        ) {
            Surface(
                color = TabletopElevated,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = cardScale.value
                        scaleY = cardScale.value
                        alpha = cardAlpha.value
                    }
                    .border(2.dp, GoldPrimary.copy(alpha = 0.72f), RoundedCornerShape(28.dp))
                    .testTag("winner_podium_dialog")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp)
                ) {
                    // Animated Trophy & Pulsing Halo
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(96.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .graphicsLayer {
                                    scaleX = haloScale
                                    scaleY = haloScale
                                    rotationZ = haloRotate
                                }
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        listOf(
                                            GoldBright.copy(alpha = 0.35f),
                                            Color.Transparent,
                                            GoldPrimary.copy(alpha = 0.45f),
                                            Color.Transparent,
                                            GoldBright.copy(alpha = 0.35f)
                                        )
                                    )
                                )
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(74.dp)
                                .graphicsLayer { translationY = trophyFloat.dp.toPx() }
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(GoldBright.copy(alpha = 0.34f), GoldPrimary.copy(alpha = 0.14f))
                                    )
                                )
                                .border(2.2.dp, GoldBright, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Winner Crown",
                                tint = GoldBright,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Congratulations Pill Banner
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(1.dp, GoldBright.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .testTag("congratulations_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CONGRATULATIONS!",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.4.sp,
                                color = GoldBright
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "${champion.name} Wins!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Champion of Voice Ludo Online",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        orderedPlayers.forEachIndexed { idx, player ->
                            val captures = gameState.captureCounts[player.color] ?: 0
                            val isChampionRow = idx == 0
                            Surface(
                                color = if (isChampionRow) GoldPrimary.copy(alpha = 0.12f) else TabletopCard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isChampionRow) {
                                            Modifier.border(
                                                1.dp,
                                                GoldPrimary.copy(alpha = 0.5f),
                                                RoundedCornerShape(14.dp)
                                            )
                                        } else Modifier
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isChampionRow) GoldBright else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(player.color.primaryColor())
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = player.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (isChampionRow) FontWeight.Bold else FontWeight.Normal,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (captures > 0) {
                                        Text(
                                            text = "$captures KO",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = GoldPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (showPlayAgain) {
                        Button(
                            enabled = !actionDispatched,
                            onClick = {
                                if (!actionDispatched) {
                                    actionDispatched = true
                                    onPlayAgain()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = TabletopElevated
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("play_again_button")
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Play Rematch", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    OutlinedButton(
                        enabled = !actionDispatched,
                        onClick = {
                            if (!actionDispatched) {
                                actionDispatched = true
                                onExitToLobby()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("exit_to_lobby_button")
                    ) {
                        Text("Back to Lobby", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
