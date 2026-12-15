package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated

@Composable
fun CornerPlayerDock(
    player: PlayerConfig,
    finishedCount: Int,
    rank: Int?,
    isActive: Boolean,
    isRightSide: Boolean,
    isTopRow: Boolean,
    diceValue: Int,
    canRoll: Boolean,
    isDiceRolling: Boolean,
    rollTrigger: Long,
    onRollClick: () -> Unit,
    diceWidth: Dp = 68.dp,
    diceHeight: Dp = 66.dp,
    modifier: Modifier = Modifier
) {
    val houseColor = player.color.primaryColor()
    val pulseTransition = rememberInfiniteTransition(label = "turn_arrow_pulse")
    val arrowShift by pulseTransition.animateFloat(
        initialValue = -3f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "turn_arrow_shift"
    )

    Column(
        horizontalAlignment = if (isRightSide) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        if (isTopRow) {
            PlayerNameStrip(
                player = player,
                finishedCount = finishedCount,
                rank = rank,
                isActive = isActive,
                isRightSide = isRightSide
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isRightSide) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isRightSide) {
                PawnAvatarBadge(
                    color = player.color,
                    isAi = player.type == PlayerType.AI,
                    rank = rank,
                    isActive = isActive
                )
                Spacer(modifier = Modifier.width(5.dp))
                if (isActive) {
                    DiceRollerView(
                        diceValue = diceValue,
                        activeColor = player.color,
                        canRoll = canRoll,
                        isRolling = isDiceRolling,
                        rollTrigger = rollTrigger,
                        playerLabel = player.name,
                        onRollClick = onRollClick,
                        compact = true,
                        compactWidth = diceWidth,
                        compactHeight = diceHeight
                    )
                    if (canRoll || isDiceRolling) {
                        TurnPointerArrow(
                            pointRight = false,
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .offset(x = (-arrowShift).dp)
                        )
                    }
                } else {
                    WaitingDiceTray(
                        houseColor = houseColor,
                        width = diceWidth,
                        height = diceHeight
                    )
                }
            } else {
                if (isActive) {
                    if (canRoll || isDiceRolling) {
                        TurnPointerArrow(
                            pointRight = true,
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .offset(x = arrowShift.dp)
                        )
                    }
                    DiceRollerView(
                        diceValue = diceValue,
                        activeColor = player.color,
                        canRoll = canRoll,
                        isRolling = isDiceRolling,
                        rollTrigger = rollTrigger,
                        playerLabel = player.name,
                        onRollClick = onRollClick,
                        compact = true,
                        compactWidth = diceWidth,
                        compactHeight = diceHeight
                    )
                } else {
                    WaitingDiceTray(
                        houseColor = houseColor,
                        width = diceWidth,
                        height = diceHeight
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                PawnAvatarBadge(
                    color = player.color,
                    isAi = player.type == PlayerType.AI,
                    rank = rank,
                    isActive = isActive
                )
            }
        }

        if (!isTopRow) {
            PlayerNameStrip(
                player = player,
                finishedCount = finishedCount,
                rank = rank,
                isActive = isActive,
                isRightSide = isRightSide
            )
        }
    }
}

@Composable
private fun PlayerNameStrip(
    player: PlayerConfig,
    finishedCount: Int,
    rank: Int?,
    isActive: Boolean,
    isRightSide: Boolean
) {
    val houseColor = player.color.primaryColor()
    Surface(
        color = if (isActive) Color(0xFF0E3E86).copy(alpha = 0.94f) else TabletopCard.copy(alpha = 0.78f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.border(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) GoldBright.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp)
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isRightSide) Arrangement.End else Arrangement.Start,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = player.name,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { idx ->
                    val isHome = idx < finishedCount
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isHome) GoldBright else houseColor.copy(alpha = 0.42f)
                            )
                    )
                }
            }
            if (rank != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldBright,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun PawnAvatarBadge(
    color: LudoColor,
    isAi: Boolean,
    rank: Int?,
    isActive: Boolean
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 50.dp, height = 60.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = if (isActive) {
                        listOf(Color(0xFF1E78E8), Color(0xFF0B377B))
                    } else {
                        listOf(Color(0xFF174A98).copy(alpha = 0.82f), Color(0xFF0A285B).copy(alpha = 0.9f))
                    }
                )
            )
            .border(
                width = if (isActive) 2.2.dp else 1.4.dp,
                color = if (isActive) GoldBright else GoldPrimary.copy(alpha = 0.48f),
                shape = shape
            )
    ) {
        if (rank != null) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = "Finished rank $rank",
                tint = GoldBright,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val headR = size.minDimension * 0.27f
                drawTeardropPinPawn(
                    headCenter = Offset(center.x, center.y - headR * 0.22f),
                    headRadius = headR,
                    houseColor = color,
                    strokeWidthPx = 2.2f
                )
            }
            if (isAi) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B1528))
                        .border(1.dp, GoldPrimary, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = "AI Bot",
                        tint = GoldBright,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WaitingDiceTray(
    houseColor: Color,
    width: Dp,
    height: Dp
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F2D63).copy(alpha = 0.65f),
                        Color(0xFF091D42).copy(alpha = 0.78f)
                    )
                )
            )
            .border(
                width = 1.4.dp,
                color = houseColor.copy(alpha = 0.38f),
                shape = shape
            )
    ) {
        Box(
            modifier = Modifier
                .size(width = width - 16.dp, height = height - 18.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
        )
    }
}

@Composable
private fun TurnPointerArrow(
    pointRight: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = 20.dp, height = 22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (pointRight) {
                moveTo(w * 0.08f, h * 0.30f)
                lineTo(w * 0.52f, h * 0.30f)
                lineTo(w * 0.52f, h * 0.08f)
                lineTo(w * 0.96f, h * 0.50f)
                lineTo(w * 0.52f, h * 0.92f)
                lineTo(w * 0.52f, h * 0.70f)
                lineTo(w * 0.08f, h * 0.70f)
                close()
            } else {
                moveTo(w * 0.92f, h * 0.30f)
                lineTo(w * 0.48f, h * 0.30f)
                lineTo(w * 0.48f, h * 0.08f)
                lineTo(w * 0.04f, h * 0.50f)
                lineTo(w * 0.48f, h * 0.92f)
                lineTo(w * 0.48f, h * 0.70f)
                lineTo(w * 0.92f, h * 0.70f)
                close()
            }
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(GoldBright, Color(0xFFFF8F00))
            )
        )
        drawPath(
            path = path,
            color = Color(0xFF451A03),
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

@Composable
fun PlayerHudCard(
    player: PlayerConfig,
    finishedCount: Int,
    rank: Int?,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val houseColor = player.color.primaryColor()
    val containerColor = if (isActive) TabletopElevated else TabletopCard.copy(alpha = 0.78f)

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(64.dp)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) GoldBright else Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(houseColor.copy(alpha = 0.22f))
                    .border(1.5.dp, houseColor, CircleShape)
            ) {
                if (rank != null) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Finished rank $rank",
                        tint = GoldBright,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension * 0.24f
                        drawTeardropPinPawn(
                            headCenter = Offset(center.x, center.y - r * 0.22f),
                            headRadius = r,
                            houseColor = player.color,
                            strokeWidthPx = 1.6f
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    repeat(4) { idx ->
                        val isHome = idx < finishedCount
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isHome) GoldPrimary else houseColor.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
            }
        }
    }
}

