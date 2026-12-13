package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LudoRepository
import com.example.data.local.SettingsRepository
import com.example.domain.ludo.LudoAiEngine
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.LudoGameState
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.domain.ludo.TurnPhase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

class LocalGameViewModel(
    private val repository: LudoRepository,
    private val settingsRepository: SettingsRepository,
    private val currentUserId: String?
) : ViewModel() {

    private var initialPlayers: List<PlayerConfig> = emptyList()
    private var autoMoveSingleChoice: Boolean = true
    private var statsRecordedForMatch = false
    private var turnJob: Job? = null

    private val _gameState = MutableStateFlow<LudoGameState?>(null)
    val gameState: StateFlow<LudoGameState?> = _gameState.asStateFlow()

    private val _isDiceRolling = MutableStateFlow(false)
    val isDiceRolling: StateFlow<Boolean> = _isDiceRolling.asStateFlow()

    private val _legalTokenIndices = MutableStateFlow<Set<Int>>(emptySet())
    val legalTokenIndices: StateFlow<Set<Int>> = _legalTokenIndices.asStateFlow()

    fun startMatch(players: List<PlayerConfig>, autoMoveSingle: Boolean) {
        turnJob?.cancel()
        initialPlayers = players
        autoMoveSingleChoice = autoMoveSingle
        statsRecordedForMatch = false
        _isDiceRolling.value = false
        val state = LudoEngine.createInitialState(players)
        _gameState.value = state
        _legalTokenIndices.value = emptySet()
        scheduleAiTurnIfNeeded(state)
    }

    fun rematch() {
        if (initialPlayers.size in 2..4) {
            startMatch(initialPlayers, autoMoveSingleChoice)
        }
    }

    fun rollDice() {
        val current = _gameState.value ?: return
        if (current.turnPhase != TurnPhase.ROLL || _isDiceRolling.value || current.isGameOver) return
        if (current.activePlayer.type == PlayerType.AI) return
        executeRoll()
    }

    fun selectToken(tokenIndex: Int) {
        val current = _gameState.value ?: return
        if (current.turnPhase != TurnPhase.MOVE || _isDiceRolling.value) return
        if (current.activePlayer.type == PlayerType.AI) return
        if (tokenIndex !in _legalTokenIndices.value) return
        executeMove(tokenIndex)
    }

    private fun executeRoll() {
        turnJob?.cancel()
        turnJob = viewModelScope.launch {
            val current = _gameState.value ?: return@launch
            _isDiceRolling.value = true
            _legalTokenIndices.value = emptySet()
            delay(360)

            val rolled = Random.nextInt(1, 7)
            val afterRoll = LudoEngine.applyRoll(current, rolled)
            _isDiceRolling.value = false
            _gameState.value = afterRoll

            if (afterRoll.turnPhase == TurnPhase.MOVE) {
                val legal = LudoEngine.getLegalMoves(afterRoll, rolled)
                _legalTokenIndices.value = legal.map { it.tokenIndex }.toSet()

                if (afterRoll.activePlayer.type == PlayerType.AI) {
                    delay(460)
                    val chosen = LudoAiEngine.chooseBestMove(
                        state = afterRoll,
                        legalMoves = legal,
                        difficulty = afterRoll.activePlayer.aiDifficulty
                    )
                    executeMove(chosen.tokenIndex)
                } else if (autoMoveSingleChoice && isSingleDistinctMove(afterRoll, legal)) {
                    delay(320)
                    executeMove(legal.first().tokenIndex)
                }
            } else {
                // No valid moves or 3 sixes -> brief pause before next AI turn
                delay(520)
                scheduleAiTurnIfNeeded(afterRoll)
            }
        }
    }

    private fun executeMove(tokenIndex: Int) {
        turnJob?.cancel()
        turnJob = viewModelScope.launch {
            val current = _gameState.value ?: return@launch
            val legalMove = LudoEngine.getLegalMoves(current, current.diceValue)
                .firstOrNull { it.tokenIndex == tokenIndex } ?: return@launch

            _legalTokenIndices.value = emptySet()
            val afterMove = LudoEngine.applyMove(current, tokenIndex)
            _gameState.value = afterMove

            val hopCount = if (legalMove.fromProgress < 0) 1 else (legalMove.toProgress - legalMove.fromProgress).coerceAtLeast(1)
            delay(hopCount * 92L + 200L)

            if (afterMove.isGameOver) {
                recordLocalStats(afterMove)
            } else {
                scheduleAiTurnIfNeeded(afterMove)
            }
        }
    }

    private fun scheduleAiTurnIfNeeded(state: LudoGameState) {
        if (!state.isGameOver && state.turnPhase == TurnPhase.ROLL && state.activePlayer.type == PlayerType.AI) {
            turnJob?.cancel()
            turnJob = viewModelScope.launch {
                delay(420)
                executeRoll()
            }
        }
    }

    private fun isSingleDistinctMove(state: LudoGameState, legal: List<com.example.domain.ludo.LudoMove>): Boolean {
        if (legal.size == 1) return true
        // If all legal moves are from Yard (-1 -> 0), any token is identical
        return legal.all { it.fromProgress == -1 }
    }

    private fun recordLocalStats(finalState: LudoGameState) {
        if (statsRecordedForMatch) return
        statsRecordedForMatch = true
        val primaryPlayer = finalState.players.firstOrNull { it.type == PlayerType.HUMAN } ?: return
        val won = finalState.finishOrder.firstOrNull() == primaryPlayer.color
        val captures = finalState.captureCounts[primaryPlayer.color] ?: 0
        viewModelScope.launch {
            if (currentUserId != null) {
                repository.recordMatchStats(currentUserId, won, captures)
            } else {
                settingsRepository.recordGuestMatchStats(won, captures)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        turnJob?.cancel()
    }
}
