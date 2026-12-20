package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LudoRepository
import com.example.data.firebase.MatchInvite
import com.example.data.firebase.OnlinePresence
import com.example.data.firebase.OnlineRoom
import com.example.data.firebase.UserProfile
import com.example.data.local.GuestStats
import com.example.data.local.LudoPreferences
import com.example.data.local.SettingsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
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

    val onlinePlayers: StateFlow<List<OnlinePresence>> = if (currentUserId == null) {
        MutableStateFlow<List<OnlinePresence>>(emptyList()).asStateFlow()
    } else {
        repository.observeOnlinePlayers()
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing online players", error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )
    }

    val incomingInvites: StateFlow<List<MatchInvite>> = if (currentUserId == null) {
        MutableStateFlow<List<MatchInvite>>(emptyList()).asStateFlow()
    } else {
        repository.observeIncomingInvites(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing incoming invites", error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )
    }

    val outgoingInvites: StateFlow<List<MatchInvite>> = if (currentUserId == null) {
        MutableStateFlow<List<MatchInvite>>(emptyList()).asStateFlow()
    } else {
        repository.observeOutgoingInvites(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing outgoing invites", error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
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

    private val _inviteNotice = MutableStateFlow<String?>(null)
    val inviteNotice: StateFlow<String?> = _inviteNotice.asStateFlow()

    private var presenceStatus = "online"
    private var presenceRoomId = ""

    init {
        if (currentUserId != null) {
            viewModelScope.launch {
                repository.ensureUserProfile(currentUserId, initialDisplayName)
                while (isActive) {
                    repository.updatePresence(
                        displayName = activeDisplayName(),
                        status = presenceStatus,
                        isOnline = true,
                        currentRoomId = presenceRoomId
                    )
                    delay(PRESENCE_HEARTBEAT_MS)
                }
            }
        }
    }

    private fun activeDisplayName(): String =
        (userProfile.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: initialDisplayName

    fun setPresenceState(status: String, roomId: String = "") {
        if (currentUserId == null) return
        if (presenceStatus == status && presenceRoomId == roomId) return
        presenceStatus = status
        presenceRoomId = roomId
        viewModelScope.launch {
            repository.updatePresence(
                displayName = activeDisplayName(),
                status = status,
                isOnline = true,
                currentRoomId = roomId
            )
        }
    }

    fun markOfflineImmediately() {
        if (currentUserId == null) return
        CoroutineScope(Dispatchers.IO + NonCancellable).launch {
            repository.updatePresence(
                displayName = activeDisplayName(),
                status = "online",
                isOnline = false,
                currentRoomId = ""
            )
        }
    }

    fun clearLobbyError() {
        _lobbyError.value = null
    }

    fun clearInviteNotice() {
        _inviteNotice.value = null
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
            val name = activeDisplayName()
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
            val name = activeDisplayName()
            val result = repository.joinRoom(roomCode, name)
            _lobbyBusy.value = false
            result.onSuccess { code ->
                onJoined(code)
            }.onFailure { err ->
                _lobbyError.value = err.localizedMessage ?: "Could not join room"
            }
        }
    }

    fun createRoomAndInvite(
        targetPlayer: OnlinePresence,
        maxPlayers: Int,
        publicRoom: Boolean,
        onRoomCreated: (String) -> Unit
    ) {
        if (_lobbyBusy.value) return
        viewModelScope.launch {
            _lobbyBusy.value = true
            _lobbyError.value = null
            _inviteNotice.value = null
            val fromName = activeDisplayName()

            // Reuse an existing open waiting room hosted by this player to avoid cluttering Your Rooms
            val reusableRoom = (myRooms.value as? UiState.Success)?.data
                ?.firstOrNull { room ->
                    room.hostUid == currentUserId &&
                        room.status == "waiting" &&
                        room.memberUids.size < room.maxPlayers.toInt()
                }

            val roomResult = if (reusableRoom != null) {
                Result.success(reusableRoom.id to reusableRoom.maxPlayers.toInt())
            } else {
                repository.createRoom(fromName, maxPlayers.coerceIn(2, 4), publicRoom)
                    .map { code -> code to maxPlayers.coerceIn(2, 4) }
            }

            roomResult.onSuccess { (roomCode, roomMaxPlayers) ->
                repository.sendMatchInvite(
                    toUid = targetPlayer.userId,
                    toName = targetPlayer.displayName,
                    fromName = fromName,
                    roomId = roomCode,
                    maxPlayers = roomMaxPlayers
                ).onSuccess {
                    _inviteNotice.value = if (reusableRoom != null) {
                        "Invited ${targetPlayer.displayName} to your waiting room $roomCode!"
                    } else {
                        "Match request sent to ${targetPlayer.displayName}!"
                    }
                }.onFailure { err ->
                    _lobbyError.value = err.localizedMessage ?: "Room ready, but failed to send request"
                }
                _lobbyBusy.value = false
                onRoomCreated(roomCode)
            }.onFailure { err ->
                _lobbyBusy.value = false
                _lobbyError.value = err.localizedMessage ?: "Failed to create room for invite"
            }
        }
    }

    fun deleteRoom(roomId: String) {
        if (_lobbyBusy.value) return
        viewModelScope.launch {
            _lobbyBusy.value = true
            _lobbyError.value = null
            _inviteNotice.value = null
            repository.deleteRoom(roomId)
                .onSuccess {
                    _inviteNotice.value = "Room $roomId removed."
                }
                .onFailure { err ->
                    _lobbyError.value = err.localizedMessage ?: "Could not remove room"
                }
            _lobbyBusy.value = false
        }
    }

    fun leaveWaitingRoom(roomId: String) {
        if (_lobbyBusy.value) return
        viewModelScope.launch {
            _lobbyBusy.value = true
            _lobbyError.value = null
            _inviteNotice.value = null
            repository.leaveWaitingRoom(roomId)
                .onSuccess {
                    _inviteNotice.value = "Left room $roomId."
                }
                .onFailure { err ->
                    _lobbyError.value = err.localizedMessage ?: "Could not leave room"
                }
            _lobbyBusy.value = false
        }
    }

    fun invitePlayerToExistingRoom(
        targetPlayer: OnlinePresence,
        roomId: String,
        maxPlayers: Int
    ) {
        viewModelScope.launch {
            _lobbyError.value = null
            val fromName = activeDisplayName()
            repository.sendMatchInvite(
                toUid = targetPlayer.userId,
                toName = targetPlayer.displayName,
                fromName = fromName,
                roomId = roomId,
                maxPlayers = maxPlayers
            ).onSuccess {
                _inviteNotice.value = "Request sent to ${targetPlayer.displayName}!"
            }.onFailure { err ->
                _lobbyError.value = err.localizedMessage ?: "Failed to send request"
            }
        }
    }

    fun acceptMatchInvite(
        invite: MatchInvite,
        onJoined: (String) -> Unit
    ) {
        if (_lobbyBusy.value) return
        viewModelScope.launch {
            _lobbyBusy.value = true
            _lobbyError.value = null
            val name = activeDisplayName()
            val joinResult = repository.joinRoom(invite.roomId, name)
            joinResult.onSuccess { roomCode ->
                repository.respondToMatchInvite(invite.id, accept = true)
                _lobbyBusy.value = false
                onJoined(roomCode)
            }.onFailure { err ->
                repository.respondToMatchInvite(invite.id, accept = false)
                _lobbyBusy.value = false
                _lobbyError.value = err.localizedMessage ?: "Room is no longer available"
            }
        }
    }

    fun declineMatchInvite(invite: MatchInvite) {
        viewModelScope.launch {
            repository.respondToMatchInvite(invite.id, accept = false)
        }
    }

    fun cancelSentInvite(inviteId: String) {
        viewModelScope.launch {
            repository.cancelMatchInvite(inviteId)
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

    override fun onCleared() {
        markOfflineImmediately()
        super.onCleared()
    }

    private companion object {
        const val TAG = "HomeViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val PRESENCE_HEARTBEAT_MS = 30_000L
    }
}
