package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopNavy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = TabletopNavy
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Standard Ludo Rules",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            RuleItem(
                icon = Icons.Default.Casino,
                tint = GoldPrimary,
                title = "Roll 6 to Enter",
                body = "Roll a 6 to deploy a pawn from your home yard onto your colored start square."
            )
            RuleItem(
                icon = Icons.Default.AutoAwesome,
                tint = GoldPrimary,
                title = "Bonus Rolls & Three 6s",
                body = "Rolling a 6, capturing an opponent, or reaching Center Home grants a bonus roll. Rolling three 6s in a row forfeits the turn!"
            )
            RuleItem(
                icon = Icons.Default.FlashOn,
                tint = LudoRed,
                title = "Captures",
                body = "Land on a single opponent pawn on a normal tile to send it back to their yard and earn a bonus roll."
            )
            RuleItem(
                icon = Icons.Default.Shield,
                tint = GoldPrimary,
                title = "Paired Pawns (Blockade)",
                body = "Two or more same-color pawns on a normal tile form a protected Pair. Single opponent pawns cannot capture a Pair or move past it!"
            )
            RuleItem(
                icon = Icons.Default.Shield,
                tint = LudoGreen,
                title = "Safe Stars & Home Stretch",
                body = "Colored start squares, gold star squares, and your colored home stretch are safe zones where no pawn can be captured."
            )
            RuleItem(
                icon = Icons.Default.EmojiEvents,
                tint = GoldPrimary,
                title = "Exact Roll to Crown",
                body = "You need the exact roll to enter the Center Crown. First player to bring all 4 pawns home wins!"
            )
        }
    }
}

@Composable
private fun RuleItem(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String
) {
    Surface(
        color = TabletopCard,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
