package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ludo.AiDifficulty
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.ui.components.primaryColor
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopNavy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalMatchSetupSheet(
    defaultPlayerName: String,
    defaultVsAi: Boolean,
    onDismiss: () -> Unit,
    onStartMatch: (List<PlayerConfig>) -> Unit
) {
    var playerCount by remember { mutableIntStateOf(if (defaultVsAi) 4 else 2) }
    var aiDifficulty by remember { mutableStateOf(AiDifficulty.TACTICAL) }

    val seatNames = remember {
        mutableStateListOf(
            defaultPlayerName.ifBlank { "Player 1" },
            if (defaultVsAi) "Bot Vega" else "Player 2",
            if (defaultVsAi) "Bot Nova" else "Player 3",
            if (defaultVsAi) "Bot Orion" else "Player 4"
        )
    }
    val seatTypes = remember {
        mutableStateListOf(
            PlayerType.HUMAN,
            if (defaultVsAi) PlayerType.AI else PlayerType.HUMAN,
            if (defaultVsAi) PlayerType.AI else PlayerType.HUMAN,
            if (defaultVsAi) PlayerType.AI else PlayerType.HUMAN
        )
    }

    val activeColors = remember(playerCount) { LudoEngine.colorsForPlayerCount(playerCount) }
    val hasAiOpponent = (0 until playerCount).any { seatTypes[it] == PlayerType.AI }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = TabletopNavy
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = if (defaultVsAi) "Play vs AI" else "Local Pass & Play",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            // Player count selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Players",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(2, 3, 4).forEach { count ->
                        FilterChip(
                            selected = playerCount == count,
                            onClick = { playerCount = count },
                            label = { Text("$count Players") },
                            modifier = Modifier.testTag("player_count_$count")
                        )
                    }
                }
            }

            if (hasAiOpponent) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "AI Strategy",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AiDifficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = aiDifficulty == diff,
                                onClick = { aiDifficulty = diff },
                                label = { Text(diff.label) }
                            )
                        }
                    }
                }
            }

            // Player seats
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                activeColors.forEachIndexed { idx, color ->
                    val type = seatTypes[idx]
                    Surface(
                        color = TabletopCard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(color.primaryColor())
                                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedTextField(
                                value = seatNames[idx],
                                onValueChange = { if (it.length <= 18) seatNames[idx] = it },
                                singleLine = true,
                                label = { Text(color.displayName) },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                color = TabletopElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (idx > 0) {
                                            val nextType = if (type == PlayerType.HUMAN) PlayerType.AI else PlayerType.HUMAN
                                            seatTypes[idx] = nextType
                                            if (nextType == PlayerType.AI && seatNames[idx].startsWith("Player")) {
                                                seatNames[idx] = "Bot ${color.displayName}"
                                            } else if (nextType == PlayerType.HUMAN && seatNames[idx].startsWith("Bot")) {
                                                seatNames[idx] = "Player ${idx + 1}"
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (type == PlayerType.AI) Icons.Default.SmartToy else Icons.Default.Person,
                                        contentDescription = type.name,
                                        tint = if (type == PlayerType.AI) GoldPrimary else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (type == PlayerType.AI) "AI" else "Human",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val configs = activeColors.mapIndexed { idx, color ->
                        PlayerConfig(
                            color = color,
                            name = seatNames[idx].trim().ifBlank { color.displayName },
                            type = seatTypes[idx],
                            aiDifficulty = aiDifficulty
                        )
                    }
                    onStartMatch(configs)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = TabletopElevated
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_local_match_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start Match", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
