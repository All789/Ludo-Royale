package com.example.data.firebase

import androidx.annotation.Keep
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoGameState
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.domain.ludo.TurnPhase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val gamesPlayed: Long = 0L,
    val wins: Long = 0L,
    val captures: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val status: String = "waiting",
    val publicRoom: Boolean = true,
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val playerNames: List<String> = emptyList(),
    val playerColors: List<String> = emptyList(),
    val tokenPositions: List<Long> = List(16) { -1L },
    val currentTurnIndex: Long = 0L,
    val turnPhase: String = "ROLL",
    val lastDice: Long = 0L,
    val consecutiveSixes: Long = 0L,
    val lastActionText: String = "",
    val winnerUid: String? = null,
    val finishOrderUids: List<String> = emptyList(),
    val turnNonce: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLudoGameState(): LudoGameState {
        val players = memberUids.mapIndexed { idx, uid ->
            val color = LudoColor.fromNameOrNull(playerColors.getOrElse(idx) { "RED" })
                ?: LudoColor.RED
            val name = playerNames.getOrElse(idx) { "Player ${idx + 1}" }
            PlayerConfig(
                color = color,
                name = name,
                type = PlayerType.HUMAN,
                uid = uid
            )
        }
        val paddedPositions = if (tokenPositions.size == 16) {
            tokenPositions.map { it.toInt() }
        } else {
            List(16) { -1 }
        }
        val tokenMap = LudoColor.entries.associateWith { color ->
            val start = color.houseOrdinal * 4
            paddedPositions.subList(start, start + 4)
        }
        val finishColors = finishOrderUids.mapNotNull { uid ->
            players.firstOrNull { it.uid == uid }?.color
        }
        val phase = when {
            status == "finished" -> TurnPhase.FINISHED
            else -> TurnPhase.fromNameOrDefault(turnPhase)
        }
        val safeTurnIndex = if (players.isEmpty()) 0 else currentTurnIndex.toInt().coerceIn(0, players.lastIndex)

        return LudoGameState(
            players = players.ifEmpty {
                listOf(
                    PlayerConfig(LudoColor.RED, "Player 1", PlayerType.HUMAN),
                    PlayerConfig(LudoColor.YELLOW, "Player 2", PlayerType.HUMAN)
                )
            },
            tokens = tokenMap,
            currentTurnIndex = safeTurnIndex,
            turnPhase = phase,
            diceValue = lastDice.toInt().coerceIn(0, 6),
            consecutiveSixes = consecutiveSixes.toInt().coerceIn(0, 3),
            finishOrder = finishColors,
            captureCounts = players.associate { it.color to 0 },
            lastMove = null,
            statusMessage = lastActionText.ifBlank { "Match in progress" },
            turnNonce = turnNonce
        )
    }
}

@Keep
@IgnoreExtraProperties
data class VoicePeer(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "Player",
    val micMuted: Boolean = false,
    val voiceJoined: Boolean = false,
    val sessionNonce: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceSignal(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val kind: String = "ICE",
    val sdp: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Long = -1L,
    val sessionNonce: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "Player",
    val senderColor: String = "BLUE",
    val text: String = "",
    @get:PropertyName("isQuickReaction")
    val isQuickReaction: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlinePresence(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val status: String = "online",
    @get:PropertyName("isOnline")
    val isOnline: Boolean = true,
    val currentRoomId: String = "",
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchInvite(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "Player",
    val toUid: String = "",
    val toName: String = "Player",
    val roomId: String = "",
    val maxPlayers: Long = 2L,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

