package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated

@Composable
fun PlayerHudCard(
    player: PlayerConfig,
    finishedCount: Int,
    rank: Int?,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val houseColor = player.color.primaryColor()
    val containerColor = if (isActive) TabletopElevated else TabletopCard.copy(alpha = 0.72f)

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(68.dp)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) houseColor else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(houseColor.copy(alpha = 0.22f))
                    .border(1.5.dp, houseColor, CircleShape)
            ) {
                if (rank != null) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Finished rank $rank",
                        tint = GoldBright,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (player.type == PlayerType.AI) Icons.Default.SmartToy else Icons.Default.Person,
                        contentDescription = player.type.name,
                        tint = houseColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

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
                    if (rank != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
