package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ludo.LudoColor
import com.example.ui.theme.BoardCream
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopMidnight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DiceRollerView(
    diceValue: Int,
    activeColor: LudoColor,
    canRoll: Boolean,
    isRolling: Boolean,
    rollTrigger: Long,
    playerLabel: String,
    onRollClick: () -> Unit,
    compact: Boolean = false,
    compactWidth: Dp = 104.dp,
    compactHeight: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val rotationAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(1f) }
    val dockScale = remember { Animatable(0.72f) }
    var displayFace by remember { mutableIntStateOf(diceValue.coerceIn(1, 6)) }

    LaunchedEffect(activeColor) {
        dockScale.snapTo(0.72f)
        dockScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    LaunchedEffect(isRolling, rollTrigger, diceValue) {
        if (isRolling) {
            launch {
                rotationAnim.animateTo(
                    targetValue = rotationAnim.value + 360f,
                    animationSpec = tween(360, easing = FastOutSlowInEasing)
                )
            }
            launch {
                scaleAnim.animateTo(1.18f, tween(160))
                scaleAnim.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
            }
            repeat(5) { idx ->
                displayFace = ((idx * 2 + (1..5).random()) % 6) + 1
                delay(60)
            }
        } else if (diceValue in 1..6) {
            displayFace = diceValue
            scaleAnim.animateTo(1.12f, tween(90))
            scaleAnim.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "dice_ready")
    val readyGlow by pulseTransition.animateFloat(
        initialValue = 0.50f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ready_glow"
    )

    val houseColor = activeColor.primaryColor()

    if (compact) {
        val showTurnArrow = canRoll || isRolling
        val arrowOffsetDp by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "arrow_bounce"
        )
        val dieSize = (compactHeight - 24.dp).coerceIn(42.dp, 54.dp)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = modifier
        ) {
            Surface(
                color = TabletopCard,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .size(width = compactWidth, height = compactHeight)
                    .graphicsLayer {
                        scaleX = dockScale.value
                        scaleY = dockScale.value
                    }
                    .shadow(
                        elevation = if (canRoll) 12.dp else 5.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = GoldBright,
                        spotColor = GoldBright
                    )
                    .border(
                        width = if (canRoll) 2.5.dp else 1.8.dp,
                        color = if (canRoll) GoldBright.copy(alpha = readyGlow) else GoldPrimary.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = canRoll && !isRolling, onClick = onRollClick)
                    .semantics {
                        contentDescription = if (canRoll) "Roll dice for $playerLabel" else "Dice showing $displayFace"
                    }
                    .testTag("dice_roll_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF1967D2).copy(alpha = if (canRoll) 0.92f else 0.72f),
                                    Color(0xFF0E3A7E)
                                )
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        DieFaceBox(
                            displayFace = displayFace,
                            houseColor = houseColor,
                            boxSize = dieSize,
                            cornerRadius = 11.dp,
                            rotationZ = rotationAnim.value,
                            scale = scaleAnim.value
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                isRolling -> "ROLL..."
                                canRoll -> "TAP ROLL"
                                diceValue in 1..6 -> "GOT $diceValue"
                                else -> "WAIT"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (canRoll) GoldBright else Color.White.copy(alpha = 0.9f),
                            maxLines = 1
                        )
                    }
                }
            }
            if (showTurnArrow) {
                Spacer(modifier = Modifier.width(arrowOffsetDp.dp))
            }
        }
        return
    }

    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 6.dp,
        modifier = modifier
            .border(
                width = if (canRoll) 2.dp else 1.dp,
                color = if (canRoll) houseColor.copy(alpha = readyGlow) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(22.dp)
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable(enabled = canRoll && !isRolling, onClick = onRollClick)
            .semantics {
                contentDescription = if (canRoll) "Roll dice for $playerLabel" else "Dice showing $displayFace"
            }
            .testTag("dice_roll_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            DieFaceBox(
                displayFace = displayFace,
                houseColor = houseColor,
                boxSize = 58.dp,
                cornerRadius = 14.dp,
                rotationZ = rotationAnim.value,
                scale = scaleAnim.value
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column {
                Text(
                    text = playerLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = when {
                        isRolling -> "Rolling..."
                        canRoll -> "Tap to Roll"
                        diceValue in 1..6 -> "Rolled $diceValue"
                        else -> "Waiting..."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (canRoll) GoldBright else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DieFaceBox(
    displayFace: Int,
    houseColor: Color,
    boxSize: Dp,
    cornerRadius: Dp,
    rotationZ: Float,
    scale: Float
) {
    val canvasSize = boxSize * 0.76f
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(boxSize)
            .graphicsLayer {
                this.rotationZ = rotationZ
                scaleX = scale
                scaleY = scale
            }
            .shadow(6.dp, RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color.White, BoardCream)
                )
            )
            .border(1.8.dp, GoldPrimary, RoundedCornerShape(cornerRadius))
    ) {
        Canvas(modifier = Modifier.size(canvasSize)) {
            val r = size.minDimension * 0.115f
            val left = size.width * 0.22f
            val centerX = size.width * 0.50f
            val right = size.width * 0.78f
            val top = size.height * 0.22f
            val centerY = size.height * 0.50f
            val bottom = size.height * 0.78f

            val pips = when (displayFace) {
                1 -> listOf(Offset(centerX, centerY))
                2 -> listOf(Offset(left, top), Offset(right, bottom))
                3 -> listOf(Offset(left, top), Offset(centerX, centerY), Offset(right, bottom))
                4 -> listOf(
                    Offset(left, top), Offset(right, top),
                    Offset(left, bottom), Offset(right, bottom)
                )
                5 -> listOf(
                    Offset(left, top), Offset(right, top),
                    Offset(centerX, centerY),
                    Offset(left, bottom), Offset(right, bottom)
                )
                else -> listOf(
                    Offset(left, top), Offset(right, top),
                    Offset(left, centerY), Offset(right, centerY),
                    Offset(left, bottom), Offset(right, bottom)
                )
            }
            val pipColor = if (displayFace == 6) houseColor else TabletopMidnight
            pips.forEach { pt ->
                drawCircle(
                    color = pipColor,
                    radius = r,
                    center = pt
                )
                drawCircle(
                    color = GoldDark.copy(alpha = 0.25f),
                    radius = r,
                    center = pt,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}
