package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.MatchInvite
import com.example.data.firebase.OnlinePresence
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight

@Composable
fun OnlinePlayersCard(
    onlinePlayers: List<OnlinePresence>,
    currentUserId: String?,
    outgoingInvites: List<MatchInvite>,
    isBusy: Boolean,
    onInvitePlayer: (OnlinePresence) -> Unit,
    modifier: Modifier = Modifier
) {
    val otherPlayers = remember(onlinePlayers, currentUserId) {
        onlinePlayers.filter { it.userId != currentUserId }
    }
    val invitedUids = remember(outgoingInvites) {
        outgoingInvites.map { it.toUid }.toSet()
    }

    Surface(
        color = TabletopElevated,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, LudoGreen.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.online_players_title, onlinePlayers.size),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = Color(0xFF065F46),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${otherPlayers.size} available",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF6EE7B7),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (otherPlayers.isEmpty()) {
                Surface(
                    color = TabletopCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.online_players_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    otherPlayers.forEach { player ->
                        OnlinePlayerRow(
                            player = player,
                            alreadyInvited = player.userId in invitedUids,
                            enabled = !isBusy && player.status != "in_match",
                            onInvite = { onInvitePlayer(player) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlinePlayerRow(
    player: OnlinePresence,
    alreadyInvited: Boolean,
    enabled: Boolean,
    onInvite: () -> Unit
) {
    val statusText = when (player.status) {
        "in_match" -> "In Match"
        "in_lobby" -> "In Online Lobby"
        else -> "Online • Available"
    }
    val statusColor = when (player.status) {
        "in_match" -> GoldBright
        else -> Color(0xFF34D399)
    }

    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.16f))
            ) {
                Text(
                    text = player.displayName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor
                )
            }
            if (alreadyInvited) {
                Surface(
                    color = Color(0xFF065F46),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.online_invited_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF6EE7B7),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Button(
                    onClick = onInvite,
                    enabled = enabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = TabletopMidnight
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("invite_player_${player.userId}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.online_invite_button),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun IncomingMatchInviteDialog(
    invite: MatchInvite,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = TabletopElevated,
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(GoldPrimary.copy(alpha = 0.18f))
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = GoldBright,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        title = {
            Text(
                text = stringResource(R.string.incoming_invite_title),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(
                        R.string.incoming_invite_body,
                        invite.fromName,
                        invite.maxPlayers.toInt()
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
                Surface(
                    color = TabletopCard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, GoldPrimary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = "Room ${invite.roomId}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GoldBright,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = TabletopMidnight
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("accept_invite_button")
            ) {
                Text(
                    text = stringResource(R.string.incoming_invite_accept),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDecline,
                enabled = !isBusy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("decline_invite_button")
            ) {
                Text(stringResource(R.string.incoming_invite_decline))
            }
        }
    )
}

@Composable
fun InviteMorePlayersDialog(
    onlinePlayers: List<OnlinePresence>,
    roomMemberUids: List<String>,
    outgoingInvites: List<MatchInvite>,
    roomId: String,
    currentUserId: String,
    onInvitePlayer: (OnlinePresence) -> Unit,
    onDismiss: () -> Unit
) {
    val candidates = remember(onlinePlayers, roomMemberUids, currentUserId) {
        onlinePlayers.filter { it.userId != currentUserId && it.userId !in roomMemberUids }
    }
    val invitedUids = remember(outgoingInvites, roomId) {
        outgoingInvites.filter { it.roomId == roomId }.map { it.toUid }.toSet()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TabletopElevated,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null,
                    tint = GoldBright
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Invite Online Players",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.back_cd),
                        tint = Color.White
                    )
                }
            }
        },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    text = stringResource(R.string.online_players_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(candidates, key = { it.userId }) { player ->
                        OnlinePlayerRow(
                            player = player,
                            alreadyInvited = player.userId in invitedUids,
                            enabled = player.status != "in_match",
                            onInvite = { onInvitePlayer(player) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = GoldBright, fontWeight = FontWeight.Bold)
            }
        }
    )
}
