package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.firebase.OnlineRoom
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight

private const val MAX_VISIBLE_FINISHED_ROOMS = 5

@Composable
fun MyRoomsAndRequestsTab(
    myRooms: List<OnlineRoom>,
    incomingInvites: List<MatchInvite>,
    outgoingInvites: List<MatchInvite>,
    currentUserId: String?,
    isBusy: Boolean,
    onEnterRoom: (String) -> Unit,
    onAcceptInvite: (MatchInvite) -> Unit,
    onDeclineInvite: (MatchInvite) -> Unit,
    onCancelOutgoingInvite: (String) -> Unit,
    onDeleteRoom: (String) -> Unit,
    onLeaveWaitingRoom: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRooms = remember(myRooms) {
        myRooms.filter { it.status == "playing" }
    }
    val waitingRooms = remember(myRooms) {
        myRooms.filter { it.status == "waiting" }
    }
    val finishedRooms = remember(myRooms) {
        myRooms.filter { it.status == "finished" }.take(MAX_VISIBLE_FINISHED_ROOMS)
    }

    var showFinished by remember { mutableStateOf(false) }
    var pendingDeleteRoom by remember { mutableStateOf<OnlineRoom?>(null) }

    val hasAnything = incomingInvites.isNotEmpty() ||
        outgoingInvites.isNotEmpty() ||
        activeRooms.isNotEmpty() ||
        waitingRooms.isNotEmpty() ||
        finishedRooms.isNotEmpty()

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (!hasAnything) {
            Surface(
                color = TabletopCard,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Inbox,
                        contentDescription = null,
                        tint = GoldBright.copy(alpha = 0.7f),
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = stringResource(R.string.rooms_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.rooms_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Column
        }

        if (incomingInvites.isNotEmpty()) {
            SectionTitle(text = stringResource(R.string.requests_incoming_title, incomingInvites.size))
            incomingInvites.forEach { invite ->
                IncomingInviteCard(
                    invite = invite,
                    isBusy = isBusy,
                    onAccept = { onAcceptInvite(invite) },
                    onDecline = { onDeclineInvite(invite) }
                )
            }
        }

        if (outgoingInvites.isNotEmpty()) {
            SectionTitle(text = stringResource(R.string.requests_sent_title, outgoingInvites.size))
            outgoingInvites.forEach { invite ->
                OutgoingInviteCard(
                    invite = invite,
                    isBusy = isBusy,
                    onCancel = { onCancelOutgoingInvite(invite.id) }
                )
            }
        }

        if (activeRooms.isNotEmpty()) {
            SectionTitle(text = stringResource(R.string.rooms_active_title, activeRooms.size))
            activeRooms.forEach { room ->
                ManagedRoomCard(
                    room = room,
                    currentUserId = currentUserId,
                    actionLabel = stringResource(R.string.room_action_resume),
                    isBusy = isBusy,
                    onOpen = { onEnterRoom(room.id) },
                    onRequestDelete = { pendingDeleteRoom = room },
                    onLeave = null
                )
            }
        }

        if (waitingRooms.isNotEmpty()) {
            SectionTitle(text = stringResource(R.string.rooms_waiting_title, waitingRooms.size))
            waitingRooms.forEach { room ->
                val isHost = room.hostUid == currentUserId
                ManagedRoomCard(
                    room = room,
                    currentUserId = currentUserId,
                    actionLabel = stringResource(R.string.room_action_lobby),
                    isBusy = isBusy,
                    onOpen = { onEnterRoom(room.id) },
                    onRequestDelete = if (isHost) ({ pendingDeleteRoom = room }) else null,
                    onLeave = if (!isHost) ({ onLeaveWaitingRoom(room.id) }) else null
                )
            }
        }

        if (finishedRooms.isNotEmpty()) {
            Surface(
                color = TabletopCard,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showFinished = !showFinished }
                    .testTag("toggle_finished_rooms")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.rooms_finished_title, finishedRooms.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(
                            if (showFinished) R.string.rooms_finished_hide else R.string.rooms_finished_show
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldBright
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showFinished) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = GoldBright
                    )
                }
            }

            if (showFinished) {
                finishedRooms.forEach { room ->
                    val isHost = room.hostUid == currentUserId
                    ManagedRoomCard(
                        room = room,
                        currentUserId = currentUserId,
                        actionLabel = stringResource(R.string.room_action_view),
                        isBusy = isBusy,
                        onOpen = { onEnterRoom(room.id) },
                        onRequestDelete = if (isHost) ({ pendingDeleteRoom = room }) else null,
                        onLeave = null
                    )
                }
            }
        }
    }

    pendingDeleteRoom?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRoom = null },
            containerColor = TabletopElevated,
            title = {
                Text(
                    text = stringResource(R.string.room_delete_confirm_title, target.id),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.room_delete_confirm_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteRoom = null
                        onDeleteRoom(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LudoRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_delete_room_button")
                ) {
                    Text(
                        text = stringResource(R.string.room_delete_confirm_button),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteRoom = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.room_delete_cancel_button), color = GoldBright)
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun IncomingInviteCard(
    invite: MatchInvite,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        color = TabletopElevated,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LudoGreen.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.incoming_invite_body,
                    invite.fromName,
                    invite.maxPlayers.toInt()
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onAccept,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = TabletopMidnight
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tab_accept_invite_${invite.id}")
                ) {
                    Text(
                        text = stringResource(R.string.incoming_invite_accept),
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onDecline,
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tab_decline_invite_${invite.id}")
                ) {
                    Text(stringResource(R.string.incoming_invite_decline))
                }
            }
        }
    }
}

@Composable
private fun OutgoingInviteCard(
    invite: MatchInvite,
    isBusy: Boolean,
    onCancel: () -> Unit
) {
    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = invite.toName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.requests_sent_subtitle, invite.roomId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onCancel,
                enabled = !isBusy,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_invite_${invite.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = Color(0xFFFFB4AB),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.requests_cancel_button),
                    color = Color(0xFFFFB4AB),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ManagedRoomCard(
    room: OnlineRoom,
    currentUserId: String?,
    actionLabel: String,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onRequestDelete: (() -> Unit)?,
    onLeave: (() -> Unit)?
) {
    val hostName = room.playerNames.firstOrNull() ?: "Player"
    val isHost = room.hostUid == currentUserId

    Surface(
        color = TabletopElevated,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("managed_room_${room.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Room ${room.id}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldBright
                )
                Text(
                    text = "${room.memberUids.size}/${room.maxPlayers} players • ${stringResource(R.string.room_host_label, hostName)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = GoldPrimary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldBright,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            if (isHost && onRequestDelete != null) {
                IconButton(
                    onClick = onRequestDelete,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("delete_room_${room.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.room_delete_cd),
                        tint = Color(0xFFFFB4AB)
                    )
                }
            } else if (onLeave != null) {
                IconButton(
                    onClick = onLeave,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("leave_room_${room.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = stringResource(R.string.room_leave_cd),
                        tint = Color.White.copy(alpha = 0.72f)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}
