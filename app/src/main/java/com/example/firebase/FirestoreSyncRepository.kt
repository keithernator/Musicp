package com.example.firebase

import android.content.Context
import com.example.R
import com.example.model.PlayerConfig
import com.example.model.TrackItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
      FirebaseFirestore.getInstance(
          context.applicationContext.getString(R.string.firestore_database_id),
      ),
  )

  private fun requireAuthenticatedUid(expectedUserId: String): String {
    val uid =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    require(uid.isNotBlank() && uid == expectedUserId) {
      "Signed-in user changed; refusing cross-user Firestore operation."
    }
    return uid
  }

  private fun isValidDocId(id: String): Boolean =
      id.length in 1..128 && DOC_ID_REGEX.matches(id)

  fun observeConfig(userId: String): Flow<UserPlayerConfig?> = flow {
    val uid = requireAuthenticatedUid(userId)
    val docRef =
        db.collection("users")
            .document(uid)
            .collection("configs")
            .document(UserPlayerConfig.DOCUMENT_ID)
    val docPath = docRef.path
    emitAll(
        docRef
            .snapshots()
            .map { snapshot ->
              if (snapshot.exists()) {
                snapshot.toObject(
                    UserPlayerConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
              } else {
                null
              }
            }
            .catch { error ->
              val firestoreError =
                  generateSequence(error) { it.cause }
                      .filterIsInstance<FirebaseFirestoreException>()
                      .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              val exceptionToLog = firestoreError ?: (error as? Exception)
              if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, OperationType.GET, docPath)
              }
              throw error
            },
    )
  }

  fun observeTracks(userId: String): Flow<List<UserTrackRecord>> = flow {
    val uid = requireAuthenticatedUid(userId)
    val colRef = db.collection("users").document(uid).collection("tracks")
    val colPath = colRef.path
    emitAll(
        colRef
            .snapshots()
            .map { querySnapshot ->
              querySnapshot.toObjects(
                  UserTrackRecord::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            }
            .catch { error ->
              val firestoreError =
                  generateSequence(error) { it.cause }
                      .filterIsInstance<FirebaseFirestoreException>()
                      .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              val exceptionToLog = firestoreError ?: (error as? Exception)
              if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, OperationType.LIST, colPath)
              }
              throw error
            },
    )
  }

  suspend fun saveConfig(userId: String, config: PlayerConfig): Result<Unit> {
    var docPath = "users/$userId/configs/${UserPlayerConfig.DOCUMENT_ID}"
    return try {
      val uid = requireAuthenticatedUid(userId)
      val docRef =
          db.collection("users")
              .document(uid)
              .collection("configs")
              .document(UserPlayerConfig.DOCUMENT_ID)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(UserPlayerConfig.toUpdateMap(config)).await()
      } else {
        docRef.set(UserPlayerConfig.toCreateMap(uid, config)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun upsertTrack(
      userId: String,
      track: TrackItem,
      builtInOverride: Boolean,
  ): Result<Unit> {
    var docPath = "users/$userId/tracks/${track.id}"
    return try {
      val uid = requireAuthenticatedUid(userId)
      require(isValidDocId(track.id)) { "Invalid Firestore track document ID: ${track.id}" }
      val docRef = db.collection("users").document(uid).collection("tracks").document(track.id)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(UserTrackRecord.toFullUpdateMap(track, builtInOverride)).await()
      } else {
        docRef.set(UserTrackRecord.toCreateMap(uid, track, builtInOverride)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateTrackLyricsAndBpm(
      userId: String,
      track: TrackItem,
      rawLyrics: String,
      bpm: Int,
  ): Result<Unit> {
    var docPath = "users/$userId/tracks/${track.id}"
    return try {
      val uid = requireAuthenticatedUid(userId)
      require(isValidDocId(track.id)) { "Invalid Firestore track document ID: ${track.id}" }
      val docRef = db.collection("users").document(uid).collection("tracks").document(track.id)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(UserTrackRecord.toLyricsUpdateMap(rawLyrics, bpm, track.durationMs)).await()
      } else {
        val updatedTrack = track.copy(rawLyricsText = rawLyrics, bpm = bpm.coerceIn(40, 220))
        docRef.set(UserTrackRecord.toCreateMap(uid, updatedTrack, track.isBuiltIn)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteTrack(userId: String, trackId: String): Result<Unit> {
    var docPath = "users/$userId/tracks/$trackId"
    return try {
      val uid = requireAuthenticatedUid(userId)
      require(isValidDocId(trackId)) { "Invalid Firestore track document ID: $trackId" }
      val docRef = db.collection("users").document(uid).collection("tracks").document(trackId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  private companion object {
    val DOC_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
  }
}
