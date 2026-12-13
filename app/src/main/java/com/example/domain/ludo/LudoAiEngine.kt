package com.example.domain.ludo

import kotlin.random.Random

object LudoAiEngine {

    fun chooseBestMove(
        state: LudoGameState,
        legalMoves: List<LudoMove>,
        difficulty: AiDifficulty
    ): LudoMove {
        require(legalMoves.isNotEmpty()) { "chooseBestMove requires at least one legal move" }
        if (legalMoves.size == 1) return legalMoves.first()

        if (difficulty == AiDifficulty.CASUAL && Random.nextFloat() < 0.25f) {
            return legalMoves.random()
        }

        return legalMoves.maxByOrNull { move ->
            scoreMove(state, move, difficulty)
        } ?: legalMoves.first()
    }

    private fun scoreMove(
        state: LudoGameState,
        move: LudoMove,
        difficulty: AiDifficulty
    ): Double {
        var score = 0.0
        val myColor = move.color

        // 1. Finishing a pawn at Center Home (+ bonus roll)
        if (move.reachedHome) {
            score += 130.0
        }

        // 2. Capturing opponent pawn(s) (+ bonus roll)
        if (move.capturedTokens.isNotEmpty()) {
            score += 110.0 * move.capturedTokens.size
        }

        // 3. Entering the board from Yard on a 6
        if (move.fromProgress == LudoBoardGeometry.PROGRESS_YARD && move.toProgress == 0) {
            val activeOut = state.tokens[myColor]?.count { it in 0..55 } ?: 0
            score += if (activeOut == 0) 95.0 else 65.0
        }

        // 4. Entering safe home stretch (51..55)
        if (move.fromProgress <= 50 && move.toProgress in 51..55) {
            score += 55.0
        }

        // 5. Landing on a safe star / start cell
        if (move.toProgress in 0..50 && LudoBoardGeometry.isSafeProgress(myColor, move.toProgress)) {
            score += 38.0
        }

        // 6. Tactical threat awareness (for Tactical difficulty)
        if (difficulty == AiDifficulty.TACTICAL) {
            val myTokens = state.tokens[myColor] ?: emptyList()
            val countAtSource = if (move.fromProgress >= 0) myTokens.count { it == move.fromProgress } else 0
            val countAtTarget = if (move.toProgress in 0..50) myTokens.count { it == move.toProgress } else 0
            val isTargetSafeSquare = LudoBoardGeometry.isSafeProgress(myColor, move.toProgress)
            val isSourceSafeSquare = LudoBoardGeometry.isSafeProgress(myColor, move.fromProgress)

            val wasSafe = isSourceSafeSquare || (move.fromProgress in 0..50 && countAtSource >= 2)
            val wasInDanger = !wasSafe && isSquareThreatened(state, myColor, move.fromProgress)
            val willBePaired = move.toProgress in 0..50 && countAtTarget >= 1
            val willBeInDanger = !willBePaired && isSquareThreatened(state, myColor, move.toProgress)

            if (wasInDanger && !willBeInDanger) {
                score += 48.0 // Escaped pursuit!
            }
            if (!wasSafe && wasInDanger && willBeInDanger) {
                score += 10.0
            }
            if (wasSafe && move.fromProgress >= 0 && willBeInDanger) {
                score -= 32.0 // Don't leave safety straight into danger unless capturing/finishing
            } else if (willBeInDanger) {
                score -= 18.0
            }

            // Friendly pairing bonus: on non-safe squares a pair is immune and blocks opponents!
            if (move.toProgress in 0..50 && countAtTarget >= 1) {
                score += if (!isTargetSafeSquare) 30.0 else 10.0
            }

            // Penalize breaking an existing non-safe pair if an opponent is lurking behind
            if (move.fromProgress in 0..50 && !isSourceSafeSquare && countAtSource == 2 &&
                isSquareThreatened(state, myColor, move.fromProgress)
            ) {
                score -= 22.0
            }
        }

        // 7. General forward advancement preference
        if (move.toProgress > 0) {
            score += move.toProgress * 0.45
        }

        // Tiny tie-breaker jitter so AI doesn't look robotic
        score += Random.nextDouble(0.0, 1.5)
        return score
    }

    private fun isSquareThreatened(
        state: LudoGameState,
        myColor: LudoColor,
        progress: Int
    ): Boolean {
        if (progress !in 0..50) return false
        if (LudoBoardGeometry.isSafeProgress(myColor, progress)) return false
        val myTrackIdx = LudoBoardGeometry.toTrackIndex(myColor, progress) ?: return false

        for (player in state.players) {
            if (player.color == myColor) continue
            val oppTokens = state.tokens[player.color] ?: continue
            val oppBlocked = LudoEngine.getBlockingTrackIndices(state, player.color)
            for (oppProg in oppTokens) {
                if (oppProg !in 0..50) continue
                val oppTrackIdx = LudoBoardGeometry.toTrackIndex(player.color, oppProg) ?: continue
                val dist = (myTrackIdx - oppTrackIdx + 52) % 52
                if (dist in 1..6) {
                    val pathBlocked = (1 until dist).any { step ->
                        ((oppTrackIdx + step) % 52) in oppBlocked
                    }
                    if (!pathBlocked) return true
                }
            }
        }
        return false
    }
}
