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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.ludo.LudoBoardGeometry
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoGameState
import com.example.ui.theme.BoardCream
import com.example.ui.theme.BoardFrameWood
import com.example.ui.theme.BoardGridLine
import com.example.ui.theme.BoardTileAlt
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoBlueDark
import com.example.ui.theme.LudoBlueLight
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoGreenDark
import com.example.ui.theme.LudoGreenLight
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoRedDark
import com.example.ui.theme.LudoRedLight
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.LudoYellowDark
import com.example.ui.theme.LudoYellowLight
import com.example.ui.theme.SafeStarTint
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

fun LudoColor.primaryColor(): Color = when (this) {
    LudoColor.RED -> LudoRed
    LudoColor.GREEN -> LudoGreen
    LudoColor.YELLOW -> LudoYellow
    LudoColor.BLUE -> LudoBlue
}

fun LudoColor.darkColor(): Color = when (this) {
    LudoColor.RED -> LudoRedDark
    LudoColor.GREEN -> LudoGreenDark
    LudoColor.YELLOW -> LudoYellowDark
    LudoColor.BLUE -> LudoBlueDark
}

fun LudoColor.lightColor(): Color = when (this) {
    LudoColor.RED -> LudoRedLight
    LudoColor.GREEN -> LudoGreenLight
    LudoColor.YELLOW -> LudoYellowLight
    LudoColor.BLUE -> LudoBlueLight
}

@Composable
fun LudoBoardView(
    gameState: LudoGameState,
    legalTokenIndices: Set<Int>,
    isInteractionEnabled: Boolean,
    onTokenClick: (Int) -> Unit,
    perspectiveColor: LudoColor = LudoColor.BLUE,
    onHopSound: () -> Unit = {},
    onHomeGoalSound: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeColor = gameState.activePlayer.color
    val rotationTurns = remember(perspectiveColor) {
        LudoBoardGeometry.quarterTurnsForBottomLeft(perspectiveColor)
    }
    val activeColorsSet = remember(gameState.players) {
        gameState.players.map { it.color }.toSet()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "token_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val centerBurstScope = rememberCoroutineScope()
    val centerBurstAnim = remember { Animatable(0f) }
    var centerBurstColor by remember { mutableStateOf(GoldBright) }

    // Compute stacking offsets for tokens sharing the exact same board coordinate
    val cellGroups = remember(gameState.tokens, activeColorsSet) {
        val grouped = mutableMapOf<Pair<Int, Int>, MutableList<Pair<LudoColor, Int>>>()
        for (color in activeColorsSet) {
            val list = gameState.tokens[color] ?: continue
            list.forEachIndexed { idx, progress ->
                if (progress >= 0) {
                    val center = LudoBoardGeometry.getBoardCenter(color, idx, progress)
                    val key = (center.first * 10).roundToInt() to (center.second * 10).roundToInt()
                    grouped.getOrPut(key) { mutableListOf() }.add(color to idx)
                }
            }
        }
        grouped
    }

    val pairedTrackCells = remember(gameState.tokens, activeColorsSet) {
        val result = mutableMapOf<Int, LudoColor>()
        for (color in activeColorsSet) {
            val list = gameState.tokens[color] ?: continue
            val counts = mutableMapOf<Int, Int>()
            for (progress in list) {
                if (progress !in 0..50) continue
                val trackIdx = LudoBoardGeometry.toTrackIndex(color, progress) ?: continue
                if (trackIdx !in LudoBoardGeometry.safeTrackIndices) {
                    counts[trackIdx] = (counts[trackIdx] ?: 0) + 1
                }
            }
            for ((trackIdx, count) in counts) {
                if (count >= 2) {
                    result[trackIdx] = color
                }
            }
        }
        result
    }

    val frameShape = RoundedCornerShape(20.dp)
    val boardInnerShape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(18.dp, frameShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(frameShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1A2D50), Color(0xFF0E1B34))
                )
            )
            .border(2.5.dp, GoldPrimary.copy(alpha = 0.72f), frameShape)
            .padding(6.dp)
            .testTag("ludo_board")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val boardWidthPx = constraints.maxWidth.toFloat()
            val boardHeightPx = constraints.maxHeight.toFloat()
            val boardSidePx = min(boardWidthPx, boardHeightPx)
            val cellSizePx = boardSidePx / LudoBoardGeometry.GRID_SIZE.toFloat()

            // Clipped board surface canvas rotated so perspectiveColor sits at bottom-left
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(boardInnerShape)
                    .background(BoardCream)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = size.minDimension / 15f
                    val pivot = Offset(size.minDimension / 2f, size.minDimension / 2f)
                    rotate(degrees = rotationTurns * 90f, pivot = pivot) {
                        drawBoardGrid(cell, activeColor, pairedTrackCells)
                        if (centerBurstAnim.value > 0f) {
                            drawCenterHomeCelebration(
                                cell = cell,
                                progress = centerBurstAnim.value,
                                accentColor = centerBurstColor
                            )
                        }
                    }
                }
            }

            // Animated Pawn Layer (unclipped inner surface so tall 3D pin pawns never clip on top row)
            for (color in activeColorsSet) {
                val progressList = gameState.tokens[color] ?: continue
                for (tokenIdx in 0..3) {
                    key(color, tokenIdx) {
                        val progress = progressList[tokenIdx]
                        val isLegal = isInteractionEnabled && color == activeColor && tokenIdx in legalTokenIndices
                        val baseCenter = LudoBoardGeometry.getBoardCenter(color, tokenIdx, progress)
                        val groupKey = (baseCenter.first * 10).roundToInt() to (baseCenter.second * 10).roundToInt()
                        val group = if (progress >= 0) cellGroups[groupKey].orEmpty() else emptyList()
                        val stackIndex = group.indexOf(color to tokenIdx).coerceAtLeast(0)
                        val stackCount = group.size.coerceAtLeast(1)

                        AnimatedLudoPawn(
                            color = color,
                            tokenIndex = tokenIdx,
                            progress = progress,
                            stackIndex = stackIndex,
                            stackCount = stackCount,
                            rotationTurns = rotationTurns,
                            cellSizePx = cellSizePx,
                            isLegal = isLegal,
                            pulseScale = pulseScale,
                            onHopSound = onHopSound,
                            onReachedHome = { finishedColor ->
                                onHomeGoalSound()
                                centerBurstColor = finishedColor.primaryColor()
                                centerBurstScope.launch {
                                    centerBurstAnim.snapTo(0.01f)
                                    centerBurstAnim.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing)
                                    )
                                    centerBurstAnim.snapTo(0f)
                                }
                            },
                            onClick = {
                                if (isLegal) onTokenClick(tokenIdx)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedLudoPawn(
    color: LudoColor,
    tokenIndex: Int,
    progress: Int,
    stackIndex: Int,
    stackCount: Int,
    rotationTurns: Int,
    cellSizePx: Float,
    isLegal: Boolean,
    pulseScale: Float,
    onHopSound: () -> Unit,
    onReachedHome: (LudoColor) -> Unit,
    onClick: () -> Unit
) {
    var lastProgress by remember(color, tokenIndex) { mutableIntStateOf(progress) }
    val initialCenter = remember(color, tokenIndex) {
        LudoBoardGeometry.getBoardCenter(color, tokenIndex, progress)
    }

    val colAnim = remember(color, tokenIndex) { Animatable(initialCenter.first) }
    val rowAnim = remember(color, tokenIndex) { Animatable(initialCenter.second) }
    val hopScale = remember(color, tokenIndex) { Animatable(1f) }
    val goalBurst = remember(color, tokenIndex) { Animatable(0f) }

    LaunchedEffect(progress) {
        if (progress != lastProgress) {
            val prevProgress = lastProgress
            val path = LudoBoardGeometry.getStepPath(color, tokenIndex, prevProgress, progress)
            lastProgress = progress
            if (progress < 0) {
                goalBurst.snapTo(0f)
                // Captured back to yard: smooth arc
                val dest = LudoBoardGeometry.getBoardCenter(color, tokenIndex, progress)
                launch { colAnim.animateTo(dest.first, tween(340, easing = FastOutSlowInEasing)) }
                launch { rowAnim.animateTo(dest.second, tween(340, easing = FastOutSlowInEasing)) }
                hopScale.animateTo(1.3f, tween(160))
                hopScale.animateTo(1f, spring(stiffness = Spring.StiffnessMedium))
            } else {
                for (step in path) {
                    onHopSound()
                    launch { colAnim.animateTo(step.first, tween(88, easing = FastOutSlowInEasing)) }
                    launch { rowAnim.animateTo(step.second, tween(88, easing = FastOutSlowInEasing)) }
                    hopScale.animateTo(1.22f, tween(44))
                    hopScale.animateTo(1f, tween(44))
                }
                if (progress == LudoBoardGeometry.PROGRESS_HOME && prevProgress in 0 until LudoBoardGeometry.PROGRESS_HOME) {
                    onReachedHome(color)
                    launch {
                        goalBurst.snapTo(0.01f)
                        goalBurst.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 880, easing = FastOutSlowInEasing)
                        )
                        goalBurst.snapTo(0f)
                    }
                    hopScale.animateTo(1.75f, tween(135, easing = FastOutSlowInEasing))
                    hopScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }
    }

    // Fan out multiple tokens occupying the same cell
    val (offsetXCells, offsetYCells) = remember(stackIndex, stackCount, progress) {
        if (stackCount <= 1 || progress < 0) {
            0f to 0f
        } else {
            val angle = (2.0 * Math.PI * stackIndex) / stackCount.toDouble()
            val radius = if (progress == LudoBoardGeometry.PROGRESS_HOME) 0.09f else 0.21f
            (cos(angle) * radius).toFloat() to (sin(angle) * radius).toFloat()
        }
    }

    val sizeScale = when {
        progress == LudoBoardGeometry.PROGRESS_HOME -> 0.62f
        stackCount >= 3 -> 0.72f
        stackCount == 2 -> 0.84f
        else -> 1f
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val pawnBoxDp = with(density) {
        maxOf(48.dp, (cellSizePx * 1.75f).toDp())
    }
    val (rotatedCol, rotatedRow) = LudoBoardGeometry.rotatePoint(
        col = colAnim.value + offsetXCells,
        row = rowAnim.value + offsetYCells,
        quarterTurns = rotationTurns
    )
    val anchorX = rotatedCol * cellSizePx
    val anchorY = rotatedRow * cellSizePx

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                val halfPx = with(this) { pawnBoxDp.toPx() / 2f }
                IntOffset(
                    (anchorX - halfPx).roundToInt(),
                    (anchorY - halfPx - cellSizePx * 0.14f).roundToInt()
                )
            }
            .size(pawnBoxDp)
            .then(
                if (isLegal) {
                    Modifier
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick
                        )
                } else Modifier
            )
            .semantics {
                contentDescription = "${color.displayName} pawn ${tokenIndex + 1}"
            }
            .testTag("pawn_${color.name.lowercase()}_$tokenIndex")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Large prominent 3D teardrop pin pawn anchored over the tile center
            val headRadius = (cellSizePx * 0.415f) * sizeScale * hopScale.value
            val headCenter = Offset(center.x, center.y - headRadius * 0.16f)
            val tipCenter = Offset(center.x, headCenter.y + headRadius * 1.46f)

            val burst = goalBurst.value
            if (burst > 0f) {
                val fade = (1f - burst).coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            GoldBright.copy(alpha = 0.72f * fade),
                            color.primaryColor().copy(alpha = 0.28f * fade),
                            Color.Transparent
                        ),
                        center = headCenter,
                        radius = headRadius * (1.5f + 2.8f * burst)
                    ),
                    radius = headRadius * (1.5f + 2.8f * burst),
                    center = headCenter
                )
                drawCircle(
                    color = GoldBright.copy(alpha = 0.92f * fade),
                    radius = headRadius * (1.1f + 2.3f * burst),
                    center = headCenter,
                    style = Stroke(width = (3.2.dp.toPx() * fade).coerceAtLeast(0.8f))
                )
                for (i in 0 until 8) {
                    val angle = Math.toRadians(i * 45.0 + burst * 95.0)
                    val dist = headRadius * (0.95f + 2.5f * burst)
                    val sx = headCenter.x + (dist * cos(angle)).toFloat()
                    val sy = headCenter.y + (dist * sin(angle)).toFloat()
                    val sparkleColor = when (i % 3) {
                        0 -> GoldBright
                        1 -> Color.White
                        else -> color.primaryColor()
                    }
                    drawStarIcon(
                        center = Offset(sx, sy),
                        outerRadius = (headRadius * 0.42f * (0.55f + 0.45f * fade)).coerceAtLeast(2f),
                        color = sparkleColor.copy(alpha = fade)
                    )
                }
            }

            if (isLegal) {
                drawCircle(
                    color = GoldBright.copy(alpha = 0.42f),
                    radius = headRadius * 1.44f * pulseScale,
                    center = headCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = headRadius * 1.18f * pulseScale,
                    center = headCenter,
                    style = Stroke(width = 2.6.dp.toPx())
                )
            } else if (progress == LudoBoardGeometry.PROGRESS_HOME) {
                drawCircle(
                    color = GoldBright.copy(alpha = 0.85f),
                    radius = headRadius * 1.12f,
                    center = headCenter,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            // Ground shadow oval under the pin tip
            drawOval(
                color = Color.Black.copy(alpha = 0.36f),
                topLeft = Offset(tipCenter.x - headRadius * 0.62f, tipCenter.y - headRadius * 0.14f),
                size = Size(headRadius * 1.24f, headRadius * 0.42f)
            )

            // Yard base ring accent under idle pawns in the yard
            if (progress < 0) {
                drawCircle(
                    color = color.darkColor().copy(alpha = 0.68f),
                    radius = headRadius * 0.72f,
                    center = tipCenter,
                    style = Stroke(width = (headRadius * 0.20f).coerceAtLeast(1.8f))
                )
            }

            drawTeardropPinPawn(
                headCenter = headCenter,
                headRadius = headRadius,
                houseColor = color,
                strokeWidthPx = (headRadius * 0.11f).coerceIn(1.5f, 3.2f)
            )
        }
    }
}

fun DrawScope.drawTeardropPinPawn(
    headCenter: Offset,
    headRadius: Float,
    houseColor: LudoColor,
    strokeWidthPx: Float = 2f
) {
    val cx = headCenter.x
    val cy = headCenter.y
    val r = headRadius
    val tipY = cy + r * 1.46f

    // Exact smooth teardrop map-pin silhouette
    val rightAngleRad = Math.toRadians(36.0)
    val leftAngleRad = Math.toRadians(144.0)
    val rightJoin = Offset(
        cx + (r * cos(rightAngleRad)).toFloat(),
        cy + (r * sin(rightAngleRad)).toFloat()
    )
    val leftJoin = Offset(
        cx + (r * cos(leftAngleRad)).toFloat(),
        cy + (r * sin(leftAngleRad)).toFloat()
    )

    val pinPath = Path().apply {
        moveTo(cx, tipY)
        quadraticTo(
            cx - r * 0.56f,
            cy + r * 1.06f,
            leftJoin.x,
            leftJoin.y
        )
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(
                left = cx - r,
                top = cy - r,
                right = cx + r,
                bottom = cy + r
            ),
            startAngleDegrees = 144f,
            sweepAngleDegrees = 252f,
            forceMoveTo = false
        )
        quadraticTo(
            cx + r * 0.56f,
            cy + r * 1.06f,
            cx,
            tipY
        )
        close()
    }

    // Metallic silver-white 3D sculpted shell
    drawPath(
        path = pinPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White,
                Color(0xFFF1F5F9),
                Color(0xFFCBD5E1)
            ),
            start = Offset(cx - r * 0.6f, cy - r * 0.9f),
            end = Offset(cx + r * 0.7f, tipY)
        )
    )

    // Crisp outer dark contour so the pawn pops on both cream & colored tiles
    drawPath(
        path = pinPath,
        color = Color(0xFF0F172A),
        style = Stroke(width = strokeWidthPx)
    )

    // Inner colored circular jewel base
    val gemRadius = r * 0.63f
    drawCircle(
        color = Color(0xFF0F172A).copy(alpha = 0.75f),
        radius = gemRadius + strokeWidthPx * 0.45f,
        center = headCenter
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                houseColor.lightColor(),
                houseColor.primaryColor(),
                houseColor.darkColor()
            ),
            center = Offset(cx - gemRadius * 0.28f, cy - gemRadius * 0.28f),
            radius = gemRadius * 1.35f
        ),
        radius = gemRadius,
        center = headCenter
    )

    // Glossy white specular glint at top-left of gem
    drawCircle(
        color = Color.White.copy(alpha = 0.62f),
        radius = gemRadius * 0.28f,
        center = Offset(cx - gemRadius * 0.30f, cy - gemRadius * 0.30f)
    )
}

private fun DrawScope.drawCenterHomeCelebration(
    cell: Float,
    progress: Float,
    accentColor: Color
) {
    val cx = 7.5f * cell
    val cy = 7.5f * cell
    val center = Offset(cx, cy)
    val fade = (1f - progress).coerceIn(0f, 1f)

    // Radiant golden flash expanding over the 3x3 Center Home box
    val glowRadius = cell * (0.6f + 2.2f * progress)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f * fade),
                GoldBright.copy(alpha = 0.55f * fade),
                accentColor.copy(alpha = 0.24f * fade),
                Color.Transparent
            ),
            center = center,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = center
    )

    // Outer & inner shockwave rings
    drawCircle(
        color = GoldBright.copy(alpha = 0.95f * fade),
        radius = cell * (0.45f + 1.85f * progress),
        center = center,
        style = Stroke(width = (4.dp.toPx() * fade).coerceAtLeast(1f))
    )
    drawCircle(
        color = accentColor.copy(alpha = 0.85f * fade),
        radius = cell * (0.30f + 1.35f * progress),
        center = center,
        style = Stroke(width = (3.dp.toPx() * fade).coerceAtLeast(1f))
    )

    // 12 orbiting & expanding golden stars
    for (i in 0 until 12) {
        val angle = Math.toRadians(i * 30.0 + progress * 135.0)
        val distance = cell * (0.38f + 1.75f * progress)
        val starCenter = Offset(
            x = cx + (distance * cos(angle)).toFloat(),
            y = cy + (distance * sin(angle)).toFloat()
        )
        val starColor = when (i % 3) {
            0 -> GoldBright
            1 -> Color.White
            else -> accentColor
        }
        drawStarIcon(
            center = starCenter,
            outerRadius = cell * (0.12f + 0.16f * fade),
            color = starColor.copy(alpha = fade)
        )
    }
}

private fun DrawScope.drawBoardGrid(
    cell: Float,
    activeColor: LudoColor,
    pairedTrackCells: Map<Int, LudoColor>
) {
    val boardSize = cell * 15f

    // 1. Subtle checkerboard track tint
    for (r in 0 until 15) {
        for (c in 0 until 15) {
            val isCorner = (r < 6 && c < 6) || (r < 6 && c > 8) || (r > 8 && c < 6) || (r > 8 && c > 8)
            val isCenter = r in 6..8 && c in 6..8
            if (!isCorner && !isCenter) {
                val tileColor = if ((r + c) % 2 == 0) BoardCream else BoardTileAlt
                drawRect(
                    color = tileColor,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell)
                )
            }
        }
    }

    // 2. Home stretches
    LudoBoardGeometry.homeStretches.forEach { (color, cells) ->
        cells.forEach { gc ->
            drawRect(
                color = color.primaryColor().copy(alpha = 0.85f),
                topLeft = Offset(gc.col * cell, gc.row * cell),
                size = Size(cell, cell)
            )
        }
    }

    // 3. Colored start squares
    LudoColor.entries.forEach { color ->
        val startCell = LudoBoardGeometry.mainTrack[color.startIndex]
        drawRect(
            color = color.primaryColor(),
            topLeft = Offset(startCell.col * cell, startCell.row * cell),
            size = Size(cell, cell)
        )
        drawStarIcon(
            center = Offset((startCell.col + 0.5f) * cell, (startCell.row + 0.5f) * cell),
            outerRadius = cell * 0.30f,
            color = Color.White.copy(alpha = 0.92f)
        )
    }

    // 4. Star safe squares
    LudoBoardGeometry.starSafeTrackIndices.forEach { idx ->
        val sc = LudoBoardGeometry.mainTrack[idx]
        drawRect(
            color = SafeStarTint,
            topLeft = Offset(sc.col * cell, sc.row * cell),
            size = Size(cell, cell)
        )
        drawStarIcon(
            center = Offset((sc.col + 0.5f) * cell, (sc.row + 0.5f) * cell),
            outerRadius = cell * 0.30f,
            color = GoldPrimary
        )
    }

    // 5. Grid lines across track cells
    for (r in 0 until 15) {
        for (c in 0 until 15) {
            val isCorner = (r < 6 && c < 6) || (r < 6 && c > 8) || (r > 8 && c < 6) || (r > 8 && c > 8)
            val isCenter = r in 6..8 && c in 6..8
            if (!isCorner && !isCenter) {
                drawRect(
                    color = BoardGridLine,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }

    // 5b. Fortified Pair (Blockade) tile highlights
    pairedTrackCells.forEach { (trackIdx, pairColor) ->
        val cellPos = LudoBoardGeometry.mainTrack[trackIdx]
        val inset = cell * 0.06f
        drawRoundRect(
            color = pairColor.primaryColor().copy(alpha = 0.22f),
            topLeft = Offset(cellPos.col * cell + inset, cellPos.row * cell + inset),
            size = Size(cell - inset * 2f, cell - inset * 2f),
            cornerRadius = CornerRadius(cell * 0.16f, cell * 0.16f)
        )
        drawRoundRect(
            color = GoldPrimary,
            topLeft = Offset(cellPos.col * cell + inset, cellPos.row * cell + inset),
            size = Size(cell - inset * 2f, cell - inset * 2f),
            cornerRadius = CornerRadius(cell * 0.16f, cell * 0.16f),
            style = Stroke(width = 1.8.dp.toPx())
        )
    }

    // 6. Four Corner Yards
    drawCornerYard(0f, 0f, cell, LudoColor.RED, activeColor == LudoColor.RED)
    drawCornerYard(9f * cell, 0f, cell, LudoColor.GREEN, activeColor == LudoColor.GREEN)
    drawCornerYard(9f * cell, 9f * cell, cell, LudoColor.YELLOW, activeColor == LudoColor.YELLOW)
    drawCornerYard(0f, 9f * cell, cell, LudoColor.BLUE, activeColor == LudoColor.BLUE)

    // 7. Center 3x3 Home Crown Triangles
    val cx = 7.5f * cell
    val cy = 7.5f * cell
    val left = 6f * cell
    val top = 6f * cell
    val right = 9f * cell
    val bottom = 9f * cell

    drawTriangle(Offset(left, top), Offset(left, bottom), Offset(cx, cy), LudoRed)
    drawTriangle(Offset(left, top), Offset(right, top), Offset(cx, cy), LudoGreen)
    drawTriangle(Offset(right, top), Offset(right, bottom), Offset(cx, cy), LudoYellow)
    drawTriangle(Offset(left, bottom), Offset(right, bottom), Offset(cx, cy), LudoBlue)

    // Center diagonals & border
    drawRect(
        color = BoardFrameWood,
        topLeft = Offset(left, top),
        size = Size(cell * 3f, cell * 3f),
        style = Stroke(width = 1.8.dp.toPx())
    )
    drawLine(BoardFrameWood, Offset(left, top), Offset(right, bottom), strokeWidth = 1.4.dp.toPx())
    drawLine(BoardFrameWood, Offset(right, top), Offset(left, bottom), strokeWidth = 1.4.dp.toPx())

    // Golden Crown Medallion at dead center
    drawCircle(
        color = BoardCream,
        radius = cell * 0.42f,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = GoldPrimary,
        radius = cell * 0.34f,
        center = Offset(cx, cy)
    )
    drawStarIcon(
        center = Offset(cx, cy),
        outerRadius = cell * 0.22f,
        color = Color.White
    )

    // Outer inner-border
    drawRect(
        color = BoardFrameWood.copy(alpha = 0.6f),
        topLeft = Offset.Zero,
        size = Size(boardSize, boardSize),
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawCornerYard(
    x: Float,
    y: Float,
    cell: Float,
    color: LudoColor,
    isActive: Boolean
) {
    val yardSize = 6f * cell
    drawRect(
        color = color.primaryColor(),
        topLeft = Offset(x, y),
        size = Size(yardSize, yardSize)
    )

    // Active turn subtle inner highlight
    if (isActive) {
        drawRect(
            color = GoldBright.copy(alpha = 0.7f),
            topLeft = Offset(x + 2.dp.toPx(), y + 2.dp.toPx()),
            size = Size(yardSize - 4.dp.toPx(), yardSize - 4.dp.toPx()),
            style = Stroke(width = 3.dp.toPx())
        )
    }

    // Inner white yard pad
    val padMargin = cell * 0.80f
    val padSize = yardSize - padMargin * 2f
    drawRoundRect(
        color = Color(0xFFFDFBF6),
        topLeft = Offset(x + padMargin, y + padMargin),
        size = Size(padSize, padSize),
        cornerRadius = CornerRadius(cell * 0.36f, cell * 0.36f)
    )
    drawRoundRect(
        color = color.darkColor().copy(alpha = 0.32f),
        topLeft = Offset(x + padMargin, y + padMargin),
        size = Size(padSize, padSize),
        cornerRadius = CornerRadius(cell * 0.36f, cell * 0.36f),
        style = Stroke(width = 1.4.dp.toPx())
    )

    // Four bold colored token base circles
    val slots = LudoBoardGeometry.yardTokenCenters[color].orEmpty()
    slots.forEach { (sc, sr) ->
        val center = Offset(sc * cell, sr * cell)
        drawCircle(
            color = color.primaryColor(),
            radius = cell * 0.52f,
            center = center
        )
        drawCircle(
            color = color.darkColor().copy(alpha = 0.55f),
            radius = cell * 0.52f,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

private fun DrawScope.drawTriangle(p1: Offset, p2: Offset, p3: Offset, color: Color) {
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawStarIcon(center: Offset, outerRadius: Float, color: Color) {
    val innerRadius = outerRadius * 0.45f
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = Math.toRadians((i * 36 - 90).toDouble())
        val px = center.x + (r * cos(angle)).toFloat()
        val py = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color)
}
