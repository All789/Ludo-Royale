package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LudoRepository
import com.example.data.firebase.OnlineRoom
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.TurnPhase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class OnlineGameViewModel(
    private val repository: LudoRepository,
    private val currentUserId: String,
    private val roomId: String
) : ViewModel() {

    private val _isDiceRolling = MutableStateFlow(false)
    val isDiceRolling: StateFlow<Boolean> = _isDiceRolling.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private var statsRecorded = false

    val roomState: StateFlow<UiState<OnlineRoom?>> = repository.observeRoom(roomId)
        .map<OnlineRoom?, UiState<OnlineRoom?>> { room ->
            if (room != null && room.status == "finished" && !statsRecorded) {
                statsRecorded = true
                val won = room.winnerUid == currentUserId
                viewModelScope.launch {
                    repository.recordMatchStats(currentUserId, won, 0)
                }
            }
            UiState.Success(room)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing room $roomId", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Connection error in room"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun clearError() {
        _actionError.value = null
    }

    fun startRoom(room: OnlineRoom) {
        viewModelScope.launch {
            _actionError.value = null
            repository.startRoom(room).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to start match"
            }
        }
    }

    fun leaveWaitingRoom(onLeft: () -> Unit) {
        viewModelScope.launch {
            repository.leaveWaitingRoom(roomId)
            onLeft()
        }
    }

    fun rollDice(room: OnlineRoom) {
        if (_isDiceRolling.value || room.status != "playing") return
        val domainState = room.toLudoGameState()
        if (domainState.turnPhase != TurnPhase.ROLL) return
        if (domainState.activePlayer.uid != currentUserId) return

        viewModelScope.launch {
            _isDiceRolling.value = true
            _actionError.value = null
            delay(360)
            val rolled = Random.nextInt(1, 7)
            val nextState = LudoEngine.applyRoll(domainState, rolled)
            _isDiceRolling.value = false

            repository.submitTurnState(room, nextState).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to sync dice roll"
            }
        }
    }

    fun selectToken(room: OnlineRoom, tokenIndex: Int) {
        if (_isDiceRolling.value || room.status != "playing") return
        val domainState = room.toLudoGameState()
        if (domainState.turnPhase != TurnPhase.MOVE) return
        if (domainState.activePlayer.uid != currentUserId) return

        val legalIndices = LudoEngine.getLegalMoves(domainState, domainState.diceValue)
            .map { it.tokenIndex }
        if (tokenIndex !in legalIndices) return

        val nextState = LudoEngine.applyMove(domainState, tokenIndex)
        viewModelScope.launch {
            _actionError.value = null
            repository.submitTurnState(room, nextState).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to sync move"
            }
        }
    }

    private companion object {
        const val TAG = "OnlineGameVM"
    }
}
