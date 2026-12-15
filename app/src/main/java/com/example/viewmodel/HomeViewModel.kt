package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LudoRepository
import com.example.data.firebase.OnlineRoom
import com.example.data.firebase.UserProfile
import com.example.data.local.GuestStats
import com.example.data.local.LudoPreferences
import com.example.data.local.SettingsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class HomeViewModel(
    private val repository: LudoRepository,
    private val settingsRepository: SettingsRepository,
    private val currentUserId: String?,
    private val initialDisplayName: String
) : ViewModel() {

    val userProfile: StateFlow<UiState<UserProfile?>> = if (currentUserId == null) {
        MutableStateFlow<UiState<UserProfile?>>(UiState.Success(null)).asStateFlow()
    } else {
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Unable to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    val myRooms: StateFlow<UiState<List<OnlineRoom>>> = if (currentUserId == null) {
        MutableStateFlow<UiState<List<OnlineRoom>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        repository.observeMyRooms(currentUserId)
            .map<List<OnlineRoom>, UiState<List<OnlineRoom>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user rooms", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Unable to load rooms"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    val publicRooms: StateFlow<UiState<List<OnlineRoom>>> = if (currentUserId == null) {
        MutableStateFlow<UiState<List<OnlineRoom>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        repository.observePublicWaitingRooms()
            .map<List<OnlineRoom>, UiState<List<OnlineRoom>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing public rooms", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Unable to load public tables"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    val preferences: StateFlow<LudoPreferences> = settingsRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LudoPreferences()
        )

    val guestStats: StateFlow<GuestStats> = settingsRepository.guestStatsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = GuestStats()
        )

    private val _lobbyBusy = MutableStateFlow(false)
    val lobbyBusy: StateFlow<Boolean> = _lobbyBusy.asStateFlow()

    private val _lobbyError = MutableStateFlow<String?>(null)
    val lobbyError: StateFlow<String?> = _lobbyError.asStateFlow()

    init {
        if (currentUserId != null) {
            viewModelScope.launch {
                repository.ensureUserProfile(currentUserId, initialDisplayName)
            }
        }
    }

    fun clearLobbyError() {
        _lobbyError.value = null
    }

    fun createOnlineRoom(
        maxPlayers: Int,
        publicRoom: Boolean,
        onRoomCreated: (String) -> Unit
    ) {
        if (_lobbyBusy.value) return
        viewModelScope.launch {
            _lobbyBusy.value = true
            _lobbyError.value = null
            val name = (userProfile.value as? UiState.Success)?.data?.displayName ?: initialDisplayName
            val result = repository.createRoom(name, maxPlayers, publicRoom)
            _lobbyBusy.value = false
            result.onSuccess { code ->
                onRoomCreated(code)
            }.onFailure { err ->
                _lobbyError.value = err.localizedMessage ?: "Failed to create room"
            }
        }
    }

    fun joinOnlineRoom(
        roomCode: String,
        onJoined: (String) -> Unit
    ) {
        if (_lobbyBusy.value) return
        viewModelScope.launch {
            _lobbyBusy.value = true
            _lobbyError.value = null
            val name = (userProfile.value as? UiState.Success)?.data?.displayName ?: initialDisplayName
            val result = repository.joinRoom(roomCode, name)
            _lobbyBusy.value = false
            result.onSuccess { code ->
                onJoined(code)
            }.onFailure { err ->
                _lobbyError.value = err.localizedMessage ?: "Could not join room"
            }
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSoundEffectsEnabled(enabled) }
    }

    fun setSoundVolume(volume: Float) {
        viewModelScope.launch { settingsRepository.setSoundVolume(volume) }
    }

    fun setAutoMoveSingleChoice(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoMoveSingleChoice(enabled) }
    }

    private companion object {
        const val TAG = "HomeViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
