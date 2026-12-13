package com.example.domain.ludo

enum class LudoColor(
    val displayName: String,
    val startIndex: Int,
    val houseOrdinal: Int
) {
    RED("Ruby", 0, 0),
    GREEN("Emerald", 13, 1),
    YELLOW("Amber", 26, 2),
    BLUE("Sapphire", 39, 3);

    companion object {
        fun fromNameOrNull(raw: String): LudoColor? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

enum class PlayerType {
    HUMAN,
    AI
}

enum class AiDifficulty(val label: String) {
    CASUAL("Casual"),
    TACTICAL("Tactical")
}

enum class TurnPhase {
    ROLL,
    MOVE,
    FINISHED;

    companion object {
        fun fromNameOrDefault(raw: String): TurnPhase =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ROLL
    }
}

data class PlayerConfig(
    val color: LudoColor,
    val name: String,
    val type: PlayerType,
    val uid: String = "",
    val aiDifficulty: AiDifficulty = AiDifficulty.TACTICAL
)

data class LudoMove(
    val color: LudoColor,
    val tokenIndex: Int,
    val fromProgress: Int,
    val toProgress: Int,
    val capturedTokens: List<Pair<LudoColor, Int>>,
    val reachedHome: Boolean
)

data class LudoGameState(
    val players: List<PlayerConfig>,
    val tokens: Map<LudoColor, List<Int>>,
    val currentTurnIndex: Int = 0,
    val turnPhase: TurnPhase = TurnPhase.ROLL,
    val diceValue: Int = 0,
    val consecutiveSixes: Int = 0,
    val finishOrder: List<LudoColor> = emptyList(),
    val captureCounts: Map<LudoColor, Int> = emptyMap(),
    val lastMove: LudoMove? = null,
    val statusMessage: String = "Roll the die to begin!",
    val turnNonce: Long = 0L
) {
    val activePlayer: PlayerConfig
        get() = players[currentTurnIndex.coerceIn(0, (players.size - 1).coerceAtLeast(0))]

    val isGameOver: Boolean
        get() = turnPhase == TurnPhase.FINISHED

    fun finishedCount(color: LudoColor): Int =
        tokens[color]?.count { it == 56 } ?: 0
}
