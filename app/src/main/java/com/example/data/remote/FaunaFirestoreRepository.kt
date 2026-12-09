package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.CommunitySighting
import com.example.data.model.IdentificationTip
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.RemoteExpeditionLog
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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

class FaunaFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserExpeditionLogs(userId: String): Flow<List<RemoteExpeditionLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for expedition logs." }
        val path = "users/$uid/expedition_logs"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("expedition_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteExpeditionLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.capturedAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertExpeditionLog(localLog: LocalExpeditionLogEntity): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val docPath = "users/${currentUid ?: "unauthenticated"}/expedition_logs/${localLog.id}"
        return try {
            val uid = requireUserId()
            check(uid == localLog.userId) { "Cross-user expedition sync refused." }
            require(localLog.speciesName.isNotBlank() && localLog.speciesName.length <= 120) {
                "Species name must be 1 to 120 characters."
            }
            val safeCategory = if (localLog.category in VALID_CATEGORIES) localLog.category else "Other"
            val safeStatus = if (localLog.conservationStatus in VALID_STATUSES) localLog.conservationStatus else "LC"
            val docRef = db.collection("users")
                .document(uid)
                .collection("expedition_logs")
                .document(localLog.id)

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mutableMapOf<String, Any?>(
                    "speciesName" to localLog.speciesName.take(120),
                    "scientificName" to localLog.scientificName.take(120),
                    "category" to safeCategory,
                    "conservationStatus" to safeStatus,
                    "notes" to localLog.notes.take(2000),
                    "latitude" to localLog.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to localLog.longitude.coerceIn(-180.0, 180.0),
                    "locationName" to localLog.locationName.take(160),
                    "hasPhoto" to localLog.hasPhoto,
                    "hasVoiceMemo" to localLog.hasVoiceMemo,
                    "voiceDurationSec" to localLog.voiceDurationSec.coerceIn(0L, 3600L),
                    "localPhotoPath" to localLog.localPhotoPath?.take(300),
                    "localAudioPath" to localLog.localAudioPath?.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                docRef.update(updateMap as Map<String, Any>).await()
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "speciesName" to localLog.speciesName.take(120),
                    "scientificName" to localLog.scientificName.take(120),
                    "category" to safeCategory,
                    "conservationStatus" to safeStatus,
                    "notes" to localLog.notes.take(2000),
                    "latitude" to localLog.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to localLog.longitude.coerceIn(-180.0, 180.0),
                    "locationName" to localLog.locationName.take(160),
                    "hasPhoto" to localLog.hasPhoto,
                    "hasVoiceMemo" to localLog.hasVoiceMemo,
                    "voiceDurationSec" to localLog.voiceDurationSec.coerceIn(0L, 3600L),
                    "localPhotoPath" to localLog.localPhotoPath?.take(300),
                    "localAudioPath" to localLog.localAudioPath?.take(300),
                    "capturedAtMillis" to localLog.capturedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpeditionLog(logId: String): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val docPath = "users/${currentUid ?: "unauthenticated"}/expedition_logs/$logId"
        return try {
            val uid = requireUserId()
            require(logId.isNotBlank())
            db.collection("users").document(uid).collection("expedition_logs").document(logId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observePublicCommunitySightings(): Flow<List<CommunitySighting>> = flow {
        val uid = requireUserId()
        val path = "community_sightings"
        emitAll(
            db.collection("community_sightings")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunitySighting::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createCommunitySighting(
        speciesName: String,
        scientificName: String,
        region: String,
        category: String,
        conservationStatus: String,
        rareAlert: Boolean,
        description: String,
        expertTip: String
    ): Result<Unit> {
        val path = "community_sightings"
        return try {
            val uid = requireUserId()
            val userName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.email?.substringBefore("@")
                ?: "Field Researcher"
            require(speciesName.isNotBlank() && speciesName.length <= 120) { "Species name required." }
            require(region.isNotBlank() && region.length <= 120) { "Region required." }
            require(description.isNotBlank() && description.length <= 1500) { "Description required." }

            val safeCategory = if (category in VALID_CATEGORIES) category else "Other"
            val safeStatus = if (conservationStatus in VALID_STATUSES) conservationStatus else "LC"
            val docRef = db.collection("community_sightings").document()
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to userName.take(80),
                "speciesName" to speciesName.trim().take(120),
                "scientificName" to scientificName.trim().take(120),
                "region" to region.trim().take(120),
                "category" to safeCategory,
                "conservationStatus" to safeStatus,
                "rareAlert" to rareAlert,
                "description" to description.trim().take(1500),
                "expertTip" to expertTip.trim().take(1000),
                "visibility" to "public",
                "verificationsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyCommunitySighting(postId: String): Result<Unit> {
        val docPath = "community_sightings/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank())
            db.collection("community_sightings").document(postId)
                .update(
                    mapOf(
                        "verificationsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeTipsForSighting(postId: String): Flow<List<IdentificationTip>> = flow {
        val uid = requireUserId()
        val path = "community_sightings/$postId/tips"
        emitAll(
            db.collection("community_sightings")
                .document(postId)
                .collection("tips")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        IdentificationTip::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addExpertTip(postId: String, tipText: String): Result<Unit> {
        val path = "community_sightings/$postId/tips"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank())
            require(tipText.isNotBlank() && tipText.length <= 800) { "Tip must be 1 to 800 characters." }
            val userName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.email?.substringBefore("@")
                ?: "Field Naturalist"
            val docRef = db.collection("community_sightings")
                .document(postId)
                .collection("tips")
                .document()
            docRef.set(
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to userName.take(80),
                    "tipText" to tipText.trim().take(800),
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    companion object {
        private val VALID_CATEGORIES = setOf("Mammal", "Bird", "Reptile", "Amphibian", "Marine", "Other")
        private val VALID_STATUSES = setOf("LC", "NT", "VU", "EN", "CR")
    }
}
