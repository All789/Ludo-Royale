package com.example.domain.ludo

object LudoEngine {

    fun colorsForPlayerCount(count: Int): List<LudoColor> = when (count.coerceIn(2, 4)) {
        2 -> listOf(LudoColor.BLUE, LudoColor.GREEN) // Bottom-Left (User) vs Top-Right (Opposite)
        3 -> listOf(LudoColor.BLUE, LudoColor.RED, LudoColor.GREEN) // Bottom-Left, Top-Left, Top-Right
        else -> listOf(LudoColor.BLUE, LudoColor.RED, LudoColor.GREEN, LudoColor.YELLOW) // Clockwise from Bottom-Left
    }

    fun createInitialState(players: List<PlayerConfig>): LudoGameState {
        require(players.size in 2..4) { "Ludo requires 2 to 4 players" }
        val initialTokens = LudoColor.entries.associateWith {
            List(4) { LudoBoardGeometry.PROGRESS_YARD }
        }
        val initialCaptures = players.associate { it.color to 0 }
        val firstPlayer = players.first()
        return LudoGameState(
            players = players,
            tokens = initialTokens,
            currentTurnIndex = 0,
            turnPhase = TurnPhase.ROLL,
            diceValue = 0,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            captureCounts = initialCaptures,
            lastMove = null,
            statusMessage = "${firstPlayer.name}'s turn to roll!",
            turnNonce = 0L
        )
    }

    fun getLegalMoves(state: LudoGameState, dice: Int): List<LudoMove> {
        if (dice !in 1..6 || state.isGameOver) return emptyList()
        val activeColor = state.activePlayer.color
        val myTokens = state.tokens[activeColor] ?: return emptyList()
        val blockedTrackIndices = getBlockingTrackIndices(state, activeColor)
        val moves = mutableListOf<LudoMove>()

        for (tokenIdx in 0..3) {
            val from = myTokens[tokenIdx]
            if (from == LudoBoardGeometry.PROGRESS_HOME) continue

            val to = when {
                from == LudoBoardGeometry.PROGRESS_YARD -> if (dice == 6) 0 else continue
                from + dice <= LudoBoardGeometry.PROGRESS_HOME -> from + dice
                else -> continue
            }

            if (isPathBlocked(activeColor, from, to, blockedTrackIndices)) {
                continue
            }

            val captured = findCapturesAt(state, activeColor, to)
            moves.add(
                LudoMove(
                    color = activeColor,
                    tokenIndex = tokenIdx,
                    fromProgress = from,
                    toProgress = to,
                    capturedTokens = captured,
                    reachedHome = (to == LudoBoardGeometry.PROGRESS_HOME)
                )
            )
        }
        return moves
    }

    /**
     * Returns all non-safe main-track indices (0..51) occupied by 2 or more tokens
     * of the same opponent color (a protected Pair / Blockade).
     */
    fun getBlockingTrackIndices(state: LudoGameState, movingColor: LudoColor): Set<Int> {
        val blocked = mutableSetOf<Int>()
        for (player in state.players) {
            if (player.color == movingColor) continue
            val oppTokens = state.tokens[player.color] ?: continue
            val countsByTrack = mutableMapOf<Int, Int>()
            for (prog in oppTokens) {
                if (prog !in 0..50) continue
                val trackIdx = LudoBoardGeometry.toTrackIndex(player.color, prog) ?: continue
                if (trackIdx !in LudoBoardGeometry.safeTrackIndices) {
                    countsByTrack[trackIdx] = (countsByTrack[trackIdx] ?: 0) + 1
                }
            }
            for ((trackIdx, count) in countsByTrack) {
                if (count >= 2) {
                    blocked.add(trackIdx)
                }
            }
        }
        return blocked
    }

    private fun isPathBlocked(
        movingColor: LudoColor,
        fromProgress: Int,
        toProgress: Int,
        blockedTrackIndices: Set<Int>
    ): Boolean {
        if (blockedTrackIndices.isEmpty() || fromProgress < 0) return false
        for (p in (fromProgress + 1)..toProgress) {
            if (p !in 0..50) continue
            val trackIdx = LudoBoardGeometry.toTrackIndex(movingColor, p) ?: continue
            if (trackIdx in blockedTrackIndices) {
                return true
            }
        }
        return false
    }

    private fun findCapturesAt(
        state: LudoGameState,
        movingColor: LudoColor,
        toProgress: Int
    ): List<Pair<LudoColor, Int>> {
        if (toProgress !in 0..50) return emptyList()
        val targetTrackIdx = LudoBoardGeometry.toTrackIndex(movingColor, toProgress) ?: return emptyList()
        if (targetTrackIdx in LudoBoardGeometry.safeTrackIndices) return emptyList()

        val captures = mutableListOf<Pair<LudoColor, Int>>()
        for (player in state.players) {
            if (player.color == movingColor) continue
            val oppTokens = state.tokens[player.color] ?: continue
            val matchingIndices = mutableListOf<Int>()
            oppTokens.forEachIndexed { oppIdx, oppProgress ->
                val oppTrack = LudoBoardGeometry.toTrackIndex(player.color, oppProgress)
                if (oppTrack == targetTrackIdx) {
                    matchingIndices.add(oppIdx)
                }
            }
            // A single pawn cannot capture an opponent Pair (2+ same-color pawns)
            if (matchingIndices.size == 1) {
                captures.add(player.color to matchingIndices.first())
            }
        }
        return captures
    }

    fun applyRoll(state: LudoGameState, dice: Int): LudoGameState {
        if (state.turnPhase != TurnPhase.ROLL || dice !in 1..6) return state
        val activePlayer = state.activePlayer
        val nextSixes = if (dice == 6) state.consecutiveSixes + 1 else 0

        // Standard Ludo rule: three consecutive 6s forfeit the turn
        if (nextSixes >= 3) {
            val nextIdx = nextActivePlayerIndex(state, state.finishOrder)
            val nextPlayer = state.players[nextIdx]
            return state.copy(
                diceValue = dice,
                consecutiveSixes = 0,
                currentTurnIndex = nextIdx,
                turnPhase = TurnPhase.ROLL,
                lastMove = null,
                statusMessage = "${activePlayer.name} rolled three 6s! Turn forfeited → ${nextPlayer.name}",
                turnNonce = state.turnNonce + 1L
            )
        }

        val legalMoves = getLegalMoves(state, dice)
        if (legalMoves.isEmpty()) {
            val nextIdx = nextActivePlayerIndex(state, state.finishOrder)
            val nextPlayer = state.players[nextIdx]
            val blockedIndices = getBlockingTrackIndices(state, activePlayer.color)
            val myTokens = state.tokens[activePlayer.color].orEmpty()
            val blockedByPair = blockedIndices.isNotEmpty() && myTokens.any { prog ->
                prog in 0 until LudoBoardGeometry.PROGRESS_HOME &&
                    prog + dice <= LudoBoardGeometry.PROGRESS_HOME &&
                    isPathBlocked(activePlayer.color, prog, prog + dice, blockedIndices)
            }
            val msg = if (blockedByPair) {
                "${activePlayer.name} rolled $dice — blocked by opponent pair! ${nextPlayer.name}'s turn"
            } else {
                "${activePlayer.name} rolled $dice — no valid moves. ${nextPlayer.name}'s turn"
            }
            return state.copy(
                diceValue = dice,
                consecutiveSixes = 0,
                currentTurnIndex = nextIdx,
                turnPhase = TurnPhase.ROLL,
                lastMove = null,
                statusMessage = msg,
                turnNonce = state.turnNonce + 1L
            )
        }

        return state.copy(
            diceValue = dice,
            consecutiveSixes = nextSixes,
            turnPhase = TurnPhase.MOVE,
            lastMove = null,
            statusMessage = "${activePlayer.name} rolled $dice! Choose a highlighted pawn",
            turnNonce = state.turnNonce + 1L
        )
    }

    fun applyMove(state: LudoGameState, tokenIndex: Int): LudoGameState {
        if (state.turnPhase != TurnPhase.MOVE) return state
        val legalMoves = getLegalMoves(state, state.diceValue)
        val move = legalMoves.firstOrNull { it.tokenIndex == tokenIndex } ?: return state

        val activePlayer = state.activePlayer
        val updatedTokens = state.tokens.toMutableMap()

        // Move active token
        val myList = updatedTokens[move.color]!!.toMutableList()
        myList[move.tokenIndex] = move.toProgress
        updatedTokens[move.color] = myList

        // Send captured opponent tokens back to yard
        for ((oppColor, oppTokenIdx) in move.capturedTokens) {
            val oppList = updatedTokens[oppColor]!!.toMutableList()
            oppList[oppTokenIdx] = LudoBoardGeometry.PROGRESS_YARD
            updatedTokens[oppColor] = oppList
        }

        val updatedCaptures = state.captureCounts.toMutableMap()
        if (move.capturedTokens.isNotEmpty()) {
            updatedCaptures[move.color] = (updatedCaptures[move.color] ?: 0) + move.capturedTokens.size
        }

        // Check if active player just finished all 4 tokens
        val newFinishOrder = state.finishOrder.toMutableList()
        val playerJustFinished = myList.all { it == LudoBoardGeometry.PROGRESS_HOME } &&
            move.color !in newFinishOrder
        if (playerJustFinished) {
            newFinishOrder.add(move.color)
        }

        // Check if match is over (<= 1 unfinished player remaining)
        val remainingPlayers = state.players.filter { it.color !in newFinishOrder }
        if (remainingPlayers.size <= 1) {
            if (remainingPlayers.size == 1) {
                newFinishOrder.add(remainingPlayers.first().color)
            }
            val winnerName = state.players.first { it.color == newFinishOrder.first() }.name
            return state.copy(
                tokens = updatedTokens,
                finishOrder = newFinishOrder,
                captureCounts = updatedCaptures,
                turnPhase = TurnPhase.FINISHED,
                consecutiveSixes = 0,
                lastMove = move,
                statusMessage = "$winnerName wins the Royal Crown!",
                turnNonce = state.turnNonce + 1L
            )
        }

        // Determine bonus roll: rolled 6, captured opponent(s), or reached center home (unless player just finished all 4)
        val earnedBonusRoll = !playerJustFinished && (
            state.diceValue == 6 ||
                move.capturedTokens.isNotEmpty() ||
                move.reachedHome
            )

        val nextTurnIdx = if (earnedBonusRoll) {
            state.currentTurnIndex
        } else {
            nextActivePlayerIndex(state, newFinishOrder)
        }
        val nextPlayer = state.players[nextTurnIdx]

        val actionMsg = when {
            playerJustFinished -> "${activePlayer.name} finished all pawns! ${nextPlayer.name}'s turn"
            move.capturedTokens.isNotEmpty() -> "${activePlayer.name} captured! Bonus roll!"
            move.reachedHome -> "${activePlayer.name} reached Home! Bonus roll!"
            state.diceValue == 6 -> "${activePlayer.name} rolled 6 — bonus roll!"
            else -> "${nextPlayer.name}'s turn to roll"
        }

        return state.copy(
            tokens = updatedTokens,
            currentTurnIndex = nextTurnIdx,
            turnPhase = TurnPhase.ROLL,
            consecutiveSixes = if (earnedBonusRoll) state.consecutiveSixes else 0,
            finishOrder = newFinishOrder,
            captureCounts = updatedCaptures,
            lastMove = move,
            statusMessage = actionMsg,
            turnNonce = state.turnNonce + 1L
        )
    }

    private fun nextActivePlayerIndex(
        state: LudoGameState,
        finishOrder: List<LudoColor>
    ): Int {
        val count = state.players.size
        for (offset in 1..count) {
            val candidate = (state.currentTurnIndex + offset) % count
            if (state.players[candidate].color !in finishOrder) {
                return candidate
            }
        }
        return state.currentTurnIndex
    }
}
