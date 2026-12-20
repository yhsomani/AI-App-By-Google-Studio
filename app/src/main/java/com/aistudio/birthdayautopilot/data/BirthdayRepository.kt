package com.aistudio.birthdayautopilot.data

import android.content.Context
import com.aistudio.birthdayautopilot.R
import com.aistudio.birthdayautopilot.data.model.BirthdayDoc
import com.aistudio.birthdayautopilot.data.model.DeliveryHandoffDoc
import com.aistudio.birthdayautopilot.data.model.MessageDraftDoc
import com.aistudio.birthdayautopilot.data.model.PersonDoc
import com.aistudio.birthdayautopilot.data.model.UserProfileDoc
import com.aistudio.birthdayautopilot.data.model.toFirestoreCreateMap
import com.aistudio.birthdayautopilot.data.model.toFirestoreUpdateMap
import com.aistudio.birthdayautopilot.domain.Birthday
import com.aistudio.birthdayautopilot.domain.BirthdayStatus
import com.aistudio.birthdayautopilot.domain.DeliveryChannel
import com.aistudio.birthdayautopilot.domain.DeliveryHandoff
import com.aistudio.birthdayautopilot.domain.DeliveryOutcome
import com.aistudio.birthdayautopilot.domain.DraftStatus
import com.aistudio.birthdayautopilot.domain.MessageDraft
import com.aistudio.birthdayautopilot.domain.MessageLength
import com.aistudio.birthdayautopilot.domain.MessageTone
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.ProviderType
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.google.firebase.Firebase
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

class BirthdayRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun peopleCol(uid: String) = userDoc(uid).collection("people")
    private fun birthdaysCol(uid: String) = userDoc(uid).collection("birthdays")
    private fun draftsCol(uid: String) = userDoc(uid).collection("drafts")
    private fun handoffsCol(uid: String) = userDoc(uid).collection("delivery_handoffs")

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operation: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    fun observeSettings(): Flow<UserSettings> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toDomain() ?: UserSettings()
                }
                .logFirestoreErrors(uid, OperationType.GET, path),
        )
    }

    fun observePeople(): Flow<List<Person>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/people"
        emitAll(
            peopleCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PersonDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { it.toDomain() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path),
        )
    }

    fun observeBirthdays(): Flow<List<Birthday>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/birthdays"
        emitAll(
            birthdaysCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BirthdayDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { it.toDomain() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path),
        )
    }

    fun observeDrafts(): Flow<List<MessageDraft>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/drafts"
        emitAll(
            draftsCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MessageDraftDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { it.toDomain() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path),
        )
    }

    fun observeDeliveryHandoffs(): Flow<List<DeliveryHandoff>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/delivery_handoffs"
        emitAll(
            handoffsCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeliveryHandoffDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { it.toDomain() }
                        .sortedByDescending { it.atMillis }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path),
        )
    }

    suspend fun saveSettings(settings: UserSettings): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            db.runTransaction { tx ->
                val existing = tx.get(ref)
                if (existing.exists()) {
                    tx.update(ref, settings.toFirestoreUpdateMap())
                } else {
                    tx.set(ref, settings.toFirestoreCreateMap(uid))
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createPerson(person: Person): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/people"
        return try {
            val uid = requireUserId()
            val ref = peopleCol(uid).document()
            path = ref.path
            ref.set(person.toFirestoreCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePerson(person: Person): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/people/${person.id}"
        return try {
            val uid = requireUserId()
            require(person.id.isNotBlank()) { "Person ID must not be blank for update." }
            val ref = peopleCol(uid).document(person.id)
            path = ref.path
            ref.update(person.toFirestoreUpdateMap(nextVersion = person.version + 1)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun softDeletePerson(person: Person): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/people/${person.id}"
        return try {
            val uid = requireUserId()
            val ref = peopleCol(uid).document(person.id)
            path = ref.path
            ref.update(
                mapOf(
                    "deletedAtMillis" to System.currentTimeMillis(),
                    "version" to (person.version + 1).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun restorePerson(person: Person): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/people/${person.id}"
        return try {
            val uid = requireUserId()
            val ref = peopleCol(uid).document(person.id)
            path = ref.path
            ref.update(
                mapOf(
                    "deletedAtMillis" to FieldValue.delete(),
                    "version" to (person.version + 1).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertBirthday(
        birthdayId: String,
        personId: String,
        cycleYear: Int,
        dateIso: String,
        status: BirthdayStatus,
        draftId: String? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/birthdays/$birthdayId"
        return try {
            val uid = requireUserId()
            val ref = birthdaysCol(uid).document(birthdayId)
            path = ref.path
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    val updates = mutableMapOf<String, Any>(
                        "cycleYear" to cycleYear.toLong(),
                        "date" to dateIso,
                        "status" to status.wire,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (draftId != null) updates["draftId"] = draftId
                    tx.update(ref, updates)
                } else {
                    val payload = buildMap<String, Any> {
                        put("userId", uid)
                        put("personId", personId)
                        put("cycleYear", cycleYear.toLong())
                        put("date", dateIso)
                        put("status", status.wire)
                        draftId?.let { put("draftId", it) }
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    tx.set(ref, payload)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDraft(
        birthdayId: String,
        personId: String,
        body: String,
        tone: MessageTone,
        length: MessageLength,
        status: DraftStatus,
        providerType: ProviderType,
        variationIndex: Int,
        nextRevision: Int,
    ): Result<MessageDraft> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/drafts/$birthdayId"
        return try {
            val uid = requireUserId()
            val trimmedBody = body.take(5000)
            val requestedRev = nextRevision.coerceAtLeast(1)
            val ref = draftsCol(uid).document(birthdayId)
            path = ref.path
            val committedRevision = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val serverRev = (snap.get("revision") as? Number)?.toInt() ?: 0
                val safeRevision = maxOf(requestedRev, serverRev + 1)
                if (snap.exists()) {
                    tx.update(
                        ref,
                        mapOf(
                            "body" to trimmedBody,
                            "tone" to tone.wire,
                            "length" to length.wire,
                            "status" to status.wire,
                            "providerType" to providerType.wire,
                            "variationIndex" to variationIndex.coerceIn(0, 1000).toLong(),
                            "revision" to safeRevision.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "birthdayId" to birthdayId,
                            "personId" to personId,
                            "body" to trimmedBody,
                            "tone" to tone.wire,
                            "length" to length.wire,
                            "status" to status.wire,
                            "providerType" to providerType.wire,
                            "variationIndex" to variationIndex.coerceIn(0, 1000).toLong(),
                            "revision" to safeRevision.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                safeRevision
            }.await()
            Result.success(
                MessageDraft(
                    id = birthdayId,
                    birthdayId = birthdayId,
                    personId = personId,
                    body = trimmedBody,
                    tone = tone,
                    length = length,
                    status = status,
                    providerType = providerType,
                    variationIndex = variationIndex.coerceIn(0, 1000),
                    revision = committedRevision,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordDeliveryHandoff(
        birthdayId: String,
        draftId: String,
        draftRevision: Int,
        bodyHash: String,
        channel: DeliveryChannel,
        outcome: DeliveryOutcome,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/delivery_handoffs"
        return try {
            val uid = requireUserId()
            val ref = handoffsCol(uid).document()
            path = ref.path
            val nowMillis = System.currentTimeMillis()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "birthdayId" to birthdayId,
                    "draftId" to draftId,
                    "draftRevision" to draftRevision.coerceAtLeast(1).toLong(),
                    "bodyHash" to bodyHash,
                    "channel" to channel.wire,
                    "outcome" to outcome.wire,
                    "atMillis" to nowMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHandoffOutcome(
        handoffId: String,
        outcome: DeliveryOutcome,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/delivery_handoffs/$handoffId"
        return try {
            val uid = requireUserId()
            val ref = handoffsCol(uid).document(handoffId)
            path = ref.path
            ref.update(
                mapOf(
                    "outcome" to outcome.wire,
                    "atMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes all user-owned Firestore records in chunked batches (<= 400 ops each),
     * then deletes the root user profile document.
     */
    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val collections = listOf(
                handoffsCol(uid),
                draftsCol(uid),
                birthdaysCol(uid),
                peopleCol(uid),
            )
            for (col in collections) {
                val snap = col.get().await()
                val refs = snap.documents.map { it.reference }
                for (chunk in refs.chunked(400)) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
