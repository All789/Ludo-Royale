package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopMidnight
import com.example.ui.theme.TabletopNavy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameIntroSplashOverlay(
    visible: Boolean,
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(380)) + scaleOut(
            targetScale = 1.06f,
            animationSpec = tween(380)
        ),
        modifier = modifier
    ) {
        GameIntroSplashContent(onIntroFinished = onIntroFinished)
    }
}

@Composable
private fun GameIntroSplashContent(
    onIntroFinished: () -> Unit
) {
    val crestScale = remember { Animatable(0.45f) }
    val crestAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(24f) }
    val pawnsConverge = remember { Animatable(0f) }
    val loadingProgress = remember { Animatable(0f) }
    var canSkip by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_aura")
    val auraRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_rotation"
    )
    val dicePulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dice_pulse"
    )

    LaunchedEffect(Unit) {
        launch {
            crestAlpha.animateTo(1f, tween(360))
        }
        launch {
            crestScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            pawnsConverge.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(260)
            launch { titleAlpha.animateTo(1f, tween(450)) }
            titleOffset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy))
        }
        launch {
            loadingProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2050, easing = FastOutSlowInEasing)
            )
        }
        delay(550)
        canSkip = true
        delay(1750)
        onIntroFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        TabletopCard,
                        TabletopNavy,
                        TabletopMidnight
                    )
                )
            )
            .safeDrawingPadding()
            .testTag("game_intro_splash")
    ) {
        // Rotating celebratory game-board light rays & 4 converging house tokens
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.42f
            val maxRadius = size.minDimension * 0.44f

            // Subtle golden radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GoldPrimary.copy(alpha = 0.24f),
                        GoldPrimary.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = maxRadius * 1.1f
                ),
                radius = maxRadius * 1.1f,
                center = Offset(cx, cy)
            )

            // Rotating tabletop sunburst rays
            rotate(degrees = auraRotation, pivot = Offset(cx, cy)) {
                val rayCount = 12
                for (i in 0 until rayCount) {
                    val angleRad = (i * (360f / rayCount)) * (PI.toFloat() / 180f)
                    val endX = cx + cos(angleRad) * maxRadius * 0.98f
                    val endY = cy + sin(angleRad) * maxRadius * 0.98f
                    drawLine(
                        color = GoldBright.copy(alpha = 0.09f),
                        start = Offset(cx, cy),
                        end = Offset(endX, endY),
                        strokeWidth = 6f
                    )
                }
            }

            // Four Ludo house tokens spiraling inward around the central crest
            val houseColors = listOf(LudoRed, LudoGreen, LudoYellow, LudoBlue)
            val orbitRadius = maxRadius * (0.85f - 0.34f * pawnsConverge.value)
            val baseSpin = pawnsConverge.value * 110f
            houseColors.forEachIndexed { idx, color ->
                val angle = (idx * 90f + 45f + baseSpin) * (PI.toFloat() / 180f)
                val px = cx + cos(angle) * orbitRadius
                val py = cy + sin(angle) * orbitRadius
                val tokenRadius = (16.dp.toPx()) * (0.65f + 0.35f * pawnsConverge.value)

                drawCircle(
                    color = color.copy(alpha = 0.28f * pawnsConverge.value),
                    radius = tokenRadius * 1.65f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = color,
                    radius = tokenRadius,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = tokenRadius * 0.42f,
                    center = Offset(px, py)
                )
            }

            // Subtle corner board-tile accent frame
            val inset = 22.dp.toPx()
            drawRoundRect(
                color = GoldPrimary.copy(alpha = 0.14f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
            )
        }

        // Optional Skip Pill after initial burst
        if (canSkip) {
            Surface(
                color = TabletopCard.copy(alpha = 0.8f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 22.dp)
                    .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onIntroFinished)
                    .testTag("splash_skip_button")
            ) {
                Text(
                    text = stringResource(R.string.splash_skip),
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldBright,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Center Gaming Emblem & Title Stack
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp)
        ) {
            // Central Shield/Emblem
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .scale(crestScale.value)
                    .alpha(crestAlpha.value)
            ) {
                Box(
                    modifier = Modifier
                        .size(146.dp)
                        .clip(RoundedCornerShape(34.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(GoldBright, GoldPrimary, GoldDark)
                            )
                        )
                        .padding(3.5.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_launcher_art),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(30.dp))
                    )
                }

                // Bouncing golden game die badge at bottom-right of crest
                Surface(
                    color = TabletopMidnight,
                    shape = CircleShape,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .scale(dicePulse)
                        .rotate(12f)
                        .size(44.dp)
                        .border(2.dp, GoldBright, CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Game Category Tag + Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .padding(top = titleOffset.value.dp.coerceAtLeast(0.dp))
            ) {
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        1.dp,
                        GoldPrimary.copy(alpha = 0.45f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.splash_category_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        color = GoldBright,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "VOICE LUDO ONLINE",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 28.sp,
                        letterSpacing = 1.2.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = GoldBright,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.splash_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(42.dp))

            // Animated Arena Loading Progress Bar
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .fillMaxWidth()
                    .alpha(titleAlpha.value)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.splash_loading_arena),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = "${(loadingProgress.value * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldBright
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(TabletopCard)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(50))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = loadingProgress.value.coerceIn(0.04f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(LudoRed, GoldPrimary, LudoGreen, LudoBlue)
                                )
                            )
                    )
                }
            }
        }
    }
}
