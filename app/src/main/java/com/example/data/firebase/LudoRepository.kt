package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.LudoEngine
import com.example.domain.ludo.LudoGameState
import com.example.domain.ludo.TurnPhase
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class LudoRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth? = null
) {
    constructor(context: Context) : this(
        db = safeFirestore(context),
        auth = safeAuth(context)
    )

    companion object {
        fun isFirebaseReady(context: Context): Boolean = try {
            val appCtx = context.applicationContext
            FirebaseApp.getApps(appCtx).isNotEmpty() || FirebaseApp.initializeApp(appCtx) != null
        } catch (_: Throwable) {
            false
        }

        fun safeAuth(context: Context): FirebaseAuth? = try {
            if (isFirebaseReady(context)) Firebase.auth else null
        } catch (_: Throwable) {
            null
        }

        fun safeFirestore(context: Context): FirebaseFirestore? = try {
            val appCtx = context.applicationContext
            if (isFirebaseReady(appCtx)) {
                FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Cloud database is unavailable in this build because google-services.json is missing.")

    private fun requireUserId(): String =
        auth?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val firestore = requireDb()
        val uid = requireUserId()
        require(uid == userId) { "Profile observation must be scoped to signed-in user." }
        val path = "users/$uid"
        emitAll(
            firestore.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, rawDisplayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            val safeName = rawDisplayName.trim().ifBlank { "Player" }.take(40)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "gamesPlayed" to 0L,
                    "wins" to 0L,
                    "captures" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchStats(userId: String, won: Boolean, capturesEarned: Int): Result<Unit> {
        val path = "users/$userId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = firestore.collection("users").document(uid)
            docRef.update(
                mapOf(
                    "gamesPlayed" to FieldValue.increment(1L),
                    "wins" to FieldValue.increment(if (won) 1L else 0L),
                    "captures" to FieldValue.increment(capturesEarned.coerceAtLeast(0).toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyRooms(userId: String): Flow<List<OnlineRoom>> = flow {
        val firestore = requireDb()
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "rooms"
        emitAll(
            firestore.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OnlineRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicWaitingRooms(): Flow<List<OnlineRoom>> = flow {
        val firestore = requireDb()
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            firestore.collection("rooms")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("publicRoom", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OnlineRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.memberUids.size < it.maxPlayers }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<OnlineRoom?> = flow {
        val firestore = requireDb()
        val uid = requireUserId()
        val cleanId = roomId.trim().uppercase()
        require(cleanId.matches(Regex("^[A-Za-z0-9_\\-]{1,128}$"))) { "Invalid room code" }
        val path = "rooms/$cleanId"
        emitAll(
            firestore.collection("rooms").document(cleanId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            OnlineRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        displayName: String,
        maxPlayers: Int,
        publicRoom: Boolean
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val clampedMax = maxPlayers.coerceIn(2, 4)
            val safeName = displayName.trim().ifBlank { "Player" }.take(40)
            val roomCode = generateRoomCode()
            docPath = "rooms/$roomCode"
            val initialColors = listOf(LudoEngine.colorsForPlayerCount(clampedMax).first().name)
            val payload = mapOf(
                "hostUid" to uid,
                "status" to "waiting",
                "publicRoom" to publicRoom,
                "maxPlayers" to clampedMax.toLong(),
                "memberUids" to listOf(uid),
                "playerNames" to listOf(safeName),
                "playerColors" to initialColors,
                "tokenPositions" to List(16) { -1L },
                "currentTurnIndex" to 0L,
                "turnPhase" to "ROLL",
                "lastDice" to 0L,
                "consecutiveSixes" to 0L,
                "lastActionText" to "$safeName created the room".take(120),
                "finishOrderUids" to emptyList<String>(),
                "turnNonce" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("rooms").document(roomCode).set(payload).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(roomCode: String, displayName: String): Result<String> {
        val cleanCode = roomCode.trim().uppercase()
        val docPath = "rooms/$cleanCode"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            require(cleanCode.matches(Regex("^[A-Z0-9_\\-]{4,16}$"))) {
                "Enter a valid room code (4-16 alphanumeric characters)."
            }
            val safeName = displayName.trim().ifBlank { "Player" }.take(40)
            val docRef = firestore.collection("rooms").document(cleanCode)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room $cleanCode was not found."))
            }
            val room = snap.toObject(OnlineRoom::class.java)
                ?: return Result.failure(IllegalStateException("Unable to read room data."))

            if (uid in room.memberUids) {
                return Result.success(cleanCode)
            }
            if (room.status != "waiting") {
                return Result.failure(IllegalStateException("Match already started."))
            }
            if (room.memberUids.size >= room.maxPlayers.toInt()) {
                return Result.failure(IllegalStateException("Room $cleanCode is full."))
            }

            val seatPalette = LudoEngine.colorsForPlayerCount(room.maxPlayers.toInt())
            val nextColor = seatPalette.firstOrNull { color ->
                color.name !in room.playerColors
            }?.name ?: LudoColor.entries.first { it.name !in room.playerColors }.name

            val updatedMembers = room.memberUids + uid
            val updatedNames = room.playerNames + safeName
            val updatedColors = room.playerColors + nextColor

            docRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "playerNames" to updatedNames,
                    "playerColors" to updatedColors,
                    "lastActionText" to "$safeName joined the match".take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(cleanCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingRoom(roomId: String): Result<Unit> {
        val docPath = "rooms/$roomId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docRef = firestore.collection("rooms").document(roomId)
            val room = docRef.get().await().toObject(OnlineRoom::class.java)
                ?: return Result.success(Unit)
            if (room.hostUid == uid) {
                docRef.delete().await()
                return Result.success(Unit)
            }
            val idx = room.memberUids.indexOf(uid)
            if (idx < 0) return Result.success(Unit)
            val leavingName = room.playerNames.getOrElse(idx) { "Player" }
            val newMembers = room.memberUids.filterIndexed { i, _ -> i != idx }
            val newNames = room.playerNames.filterIndexed { i, _ -> i != idx }
            val newColors = room.playerColors.filterIndexed { i, _ -> i != idx }
            docRef.update(
                mapOf(
                    "memberUids" to newMembers,
                    "playerNames" to newNames,
                    "playerColors" to newColors,
                    "lastActionText" to "$leavingName left the lobby".take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startRoom(room: OnlineRoom): Result<Unit> {
        val docPath = "rooms/${room.id}"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            check(room.hostUid == uid) { "Only the host can start the match." }
            require(room.memberUids.size >= 2) { "Need at least 2 players to start." }
            firestore.collection("rooms").document(room.id).update(
                mapOf(
                    "status" to "playing",
                    "turnPhase" to "ROLL",
                    "currentTurnIndex" to 0L,
                    "lastActionText" to "Match started! ${room.playerNames.firstOrNull() ?: "Player 1"}'s roll".take(120),
                    "turnNonce" to (room.turnNonce + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitTurnState(
        room: OnlineRoom,
        nextState: LudoGameState
    ): Result<Unit> {
        val docPath = "rooms/${room.id}"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val expectedTurnUid = room.memberUids.getOrNull(room.currentTurnIndex.toInt())
            check(expectedTurnUid == uid) { "Not your turn!" }

            val flatPositions = MutableList(16) { -1L }
            for (color in LudoColor.entries) {
                val list = nextState.tokens[color] ?: continue
                val offset = color.houseOrdinal * 4
                for (i in 0..3) {
                    flatPositions[offset + i] = (list.getOrNull(i) ?: -1).toLong()
                }
            }

            val finishUids = nextState.finishOrder.mapNotNull { finishedColor ->
                nextState.players.firstOrNull { it.color == finishedColor }?.uid
                    ?.takeIf { it.isNotBlank() }
            }
            val newStatus = if (nextState.turnPhase == TurnPhase.FINISHED) "finished" else "playing"
            val winnerUid = if (newStatus == "finished") finishUids.firstOrNull() else null

            val payload = mapOf(
                "tokenPositions" to flatPositions,
                "currentTurnIndex" to nextState.currentTurnIndex.toLong(),
                "turnPhase" to nextState.turnPhase.name,
                "lastDice" to nextState.diceValue.toLong(),
                "consecutiveSixes" to nextState.consecutiveSixes.toLong(),
                "lastActionText" to nextState.statusMessage.take(120),
                "status" to newStatus,
                "winnerUid" to winnerUid,
                "finishOrderUids" to finishUids,
                "turnNonce" to (room.turnNonce + 1L),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            firestore.collection("rooms").document(room.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRoom(roomId: String): Result<Unit> {
        val docPath = "rooms/$roomId"
        return try {
            val firestore = requireDb()
            requireUserId()
            firestore.collection("rooms").document(roomId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(alphabet[Random.nextInt(alphabet.length)])
            }
        }
    }
}
