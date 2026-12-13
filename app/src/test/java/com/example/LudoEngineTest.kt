package com.example

import com.example.domain.ludo.AiDifficulty
import com.example.domain.ludo.LudoAiEngine
import com.example.domain.ludo.LudoBoardGeometry
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.domain.ludo.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoEngineTest {

    private fun twoPlayers() = listOf(
        PlayerConfig(LudoColor.RED, "Alice", PlayerType.HUMAN),
        PlayerConfig(LudoColor.YELLOW, "Bot", PlayerType.AI)
    )

    @Test
    fun yardTokensRequireSixToSpawn() {
        val state = LudoEngine.createInitialState(twoPlayers())
        assertTrue(LudoEngine.getLegalMoves(state, 4).isEmpty())

        val afterFour = LudoEngine.applyRoll(state, 4)
        assertEquals(1, afterFour.currentTurnIndex)
        assertEquals(TurnPhase.ROLL, afterFour.turnPhase)

        val movesOnSix = LudoEngine.getLegalMoves(state, 6)
        assertEquals(4, movesOnSix.size)
        assertTrue(movesOnSix.all { it.toProgress == 0 })
    }

    @Test
    fun threeConsecutiveSixesForfeitTurn() {
        var state = LudoEngine.createInitialState(twoPlayers())
        // First 6 -> spawn token 0 (bonus roll)
        state = LudoEngine.applyRoll(state, 6)
        state = LudoEngine.applyMove(state, 0)
        assertEquals(0, state.currentTurnIndex)
        assertEquals(1, state.consecutiveSixes)

        // Second 6 -> move token 0 to 6 (bonus roll)
        state = LudoEngine.applyRoll(state, 6)
        state = LudoEngine.applyMove(state, 0)
        assertEquals(0, state.currentTurnIndex)
        assertEquals(2, state.consecutiveSixes)

        // Third 6 -> forfeited! Passes to Yellow
        state = LudoEngine.applyRoll(state, 6)
        assertEquals(1, state.currentTurnIndex)
        assertEquals(0, state.consecutiveSixes)
        assertEquals(TurnPhase.ROLL, state.turnPhase)
    }

    @Test
    fun captureOnNonSafeSquareSendsOpponentToYardAndGrantsBonusRoll() {
        val base = LudoEngine.createInitialState(twoPlayers())
        // Red at progress 1 (track index 1 - non-safe), Yellow at progress 29 (track index (26+29)%52 = 3)
        // Red rolls 2 -> lands on track index 3, capturing Yellow!
        val state = base.copy(
            tokens = base.tokens.toMutableMap().apply {
                put(LudoColor.RED, listOf(1, -1, -1, -1))
                put(LudoColor.YELLOW, listOf(29, -1, -1, -1))
            }
        )
        val afterRoll = LudoEngine.applyRoll(state, 2)
        val afterMove = LudoEngine.applyMove(afterRoll, 0)

        assertEquals(3, afterMove.tokens[LudoColor.RED]?.get(0))
        assertEquals(LudoBoardGeometry.PROGRESS_YARD, afterMove.tokens[LudoColor.YELLOW]?.get(0))
        assertEquals(0, afterMove.currentTurnIndex) // Bonus roll!
        assertEquals(1, afterMove.captureCounts[LudoColor.RED])
    }

    @Test
    fun safeStarSquarePreventsCapture() {
        val base = LudoEngine.createInitialState(twoPlayers())
        // Track index 8 is a star safe square (Red progress 8; Yellow progress 34 since (26+34)%52 = 8)
        val state = base.copy(
            tokens = base.tokens.toMutableMap().apply {
                put(LudoColor.RED, listOf(5, -1, -1, -1))
                put(LudoColor.YELLOW, listOf(34, -1, -1, -1))
            }
        )
        val afterRoll = LudoEngine.applyRoll(state, 3)
        val afterMove = LudoEngine.applyMove(afterRoll, 0)

        assertEquals(8, afterMove.tokens[LudoColor.RED]?.get(0))
        assertEquals(34, afterMove.tokens[LudoColor.YELLOW]?.get(0)) // Not captured!
        assertEquals(1, afterMove.currentTurnIndex) // Turn passes
    }

    @Test
    fun tacticalAiPrefersCaptureAndWinningHomeFinish() {
        val base = LudoEngine.createInitialState(twoPlayers())
        val state = base.copy(
            currentTurnIndex = 1,
            tokens = base.tokens.toMutableMap().apply {
                put(LudoColor.RED, listOf(29, -1, -1, -1)) // Track index 29
                put(LudoColor.YELLOW, listOf(53, 0, -1, -1)) // Token 0 can finish (53+3=56), Token 1 can capture (0+3=3 -> (26+3)%52=29)
            }
        )
        val afterRoll = LudoEngine.applyRoll(state, 3)
        val legal = LudoEngine.getLegalMoves(afterRoll, 3)
        val chosen = LudoAiEngine.chooseBestMove(afterRoll, legal, AiDifficulty.TACTICAL)
        assertEquals(0, chosen.tokenIndex) // Winning finish prioritized
    }

    @Test
    fun mainPlayerSeatedAtBottomLeftAndBoardRotatesAnyColorToBottomLeft() {
        assertEquals(listOf(LudoColor.BLUE, LudoColor.GREEN), LudoEngine.colorsForPlayerCount(2))
        assertEquals(listOf(LudoColor.BLUE, LudoColor.RED, LudoColor.GREEN), LudoEngine.colorsForPlayerCount(3))
        assertEquals(
            listOf(LudoColor.BLUE, LudoColor.RED, LudoColor.GREEN, LudoColor.YELLOW),
            LudoEngine.colorsForPlayerCount(4)
        )

        // Rotating any color's yard center (col, row) by quarterTurnsForBottomLeft places it in Bottom-Left (col < 6, row > 9)
        for (color in LudoColor.entries) {
            val turns = LudoBoardGeometry.quarterTurnsForBottomLeft(color)
            val yardCenter = LudoBoardGeometry.getBoardCenter(color, 0, LudoBoardGeometry.PROGRESS_YARD)
            val (rotCol, rotRow) = LudoBoardGeometry.rotatePoint(yardCenter.first, yardCenter.second, turns)
            assertTrue("Expected $color col < 6, got $rotCol", rotCol < 6f)
            assertTrue("Expected $color row > 9, got $rotRow", rotRow > 9f)
        }
    }

    @Test
    fun opponentPairCannotBeCapturedOrPassedBySinglePawn() {
        val base = LudoEngine.createInitialState(twoPlayers())
        // Red token 0 at progress 1 (track 1), Red token 1 at progress 15 (track 15)
        // Yellow forms a pair at track 3 (Yellow progress 29 -> (26+29)%52 = 3, non-safe)
        val state = base.copy(
            tokens = base.tokens.toMutableMap().apply {
                put(LudoColor.RED, listOf(1, 15, -1, -1))
                put(LudoColor.YELLOW, listOf(29, 29, -1, -1))
            }
        )

        // Roll 1 -> Red token 0 can step to progress 2 (right before Yellow's pair at 3)
        val movesOn1 = LudoEngine.getLegalMoves(state, 1).map { it.tokenIndex }.toSet()
        assertEquals(setOf(0, 1), movesOn1)

        // Roll 2 -> Red token 0 would land directly on Yellow's pair at track 3 -> blocked! Only token 1 is legal
        val movesOn2 = LudoEngine.getLegalMoves(state, 2).map { it.tokenIndex }.toSet()
        assertEquals(setOf(1), movesOn2)

        // Roll 4 -> Red token 0 would pass over Yellow's pair at track 3 (1 -> 5) -> blocked! Only token 1 is legal
        val movesOn4 = LudoEngine.getLegalMoves(state, 4).map { it.tokenIndex }.toSet()
        assertEquals(setOf(1), movesOn4)

        // If Red only has token 0 out (behind the pair), rolling 2 or 4 passes the turn cleanly
        val onlyBlockedToken = base.copy(
            tokens = base.tokens.toMutableMap().apply {
                put(LudoColor.RED, listOf(1, -1, -1, -1))
                put(LudoColor.YELLOW, listOf(29, 29, -1, -1))
            }
        )
        val afterBlockedRoll = LudoEngine.applyRoll(onlyBlockedToken, 4)
        assertEquals(1, afterBlockedRoll.currentTurnIndex)
        assertEquals(TurnPhase.ROLL, afterBlockedRoll.turnPhase)
        assertEquals(listOf(29, 29, -1, -1), afterBlockedRoll.tokens[LudoColor.YELLOW])
    }

    @Test
    fun pairOnSafeStartOrStarSquareDoesNotBlockSpawningOrPassing() {
        val base = LudoEngine.createInitialState(twoPlayers())
        // Yellow parks a pair on Red's safe start square (track 0 -> Yellow progress 26)
        // and another pair on star square (track 8 -> Yellow progress 34)
        val state = base.copy(
            tokens = base.tokens.toMutableMap().apply {
                put(LudoColor.RED, listOf(-1, 6, -1, -1))
                put(LudoColor.YELLOW, listOf(26, 26, 34, 34))
            }
        )
        // Red can spawn token 0 onto track 0 on a 6, and token 1 can pass star track 8 (6 -> 10) on a 4
        val movesOn6 = LudoEngine.getLegalMoves(state, 6)
        assertTrue(movesOn6.any { it.tokenIndex == 0 && it.toProgress == 0 })

        val movesOn4 = LudoEngine.getLegalMoves(state, 4)
        assertTrue(movesOn4.any { it.tokenIndex == 1 && it.toProgress == 10 })
    }
}
