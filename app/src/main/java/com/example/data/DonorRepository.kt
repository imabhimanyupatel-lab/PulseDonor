package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class DonorRepository(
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

    fun observeDonors(userId: String, isAdmin: Boolean = false): Flow<List<Donor>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = if (isAdmin) "donors (collectionGroup)" else "users/$uid/donors"
        val query = if (isAdmin) {
            db.collectionGroup("donors")
        } else {
            db.collection("users").document(uid).collection("donors")
        }
        emitAll(
            query
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Donor::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun addDonor(input: DonorFormInput): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/donors"
        return try {
            val validationError = input.validate()
            require(validationError == null) { validationError ?: "Invalid donor input" }
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("donors").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "fullName" to input.fullName.trim(),
                "bloodGroup" to input.bloodGroup.label,
                "phone" to input.phone.trim(),
                "alternatePhone" to input.alternatePhone.trim().takeIf { it.isNotEmpty() },
                "email" to input.email.trim().takeIf { it.isNotEmpty() },
                "city" to input.city.trim(),
                "address" to input.address.trim().takeIf { it.isNotEmpty() },
                "age" to input.age.toLong(),
                "gender" to input.gender.label,
                "available" to input.available,
                "lastDonationDate" to input.lastDonationDate.trim().takeIf { it.isNotEmpty() },
                "donationCount" to input.donationCount.toLong(),
                "notes" to input.notes.trim().takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDonor(
        donorId: String,
        ownerUserId: String,
        input: DonorFormInput
    ): Result<Unit> {
        var docPath = "users/${ownerUserId.ifBlank { auth.currentUser?.uid ?: "unauthenticated" }}/donors/$donorId"
        return try {
            require(donorId.isNotBlank()) { "Donor ID must not be blank for update." }
            val validationError = input.validate()
            require(validationError == null) { validationError ?: "Invalid donor input" }
            val uid = requireUserId()
            val targetUid = ownerUserId.takeIf { it.isNotBlank() } ?: uid
            val docRef = db.collection("users").document(targetUid).collection("donors").document(donorId)
            docPath = docRef.path

            val updates = mapOf<String, Any>(
                "fullName" to input.fullName.trim(),
                "bloodGroup" to input.bloodGroup.label,
                "phone" to input.phone.trim(),
                "alternatePhone" to (input.alternatePhone.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "email" to (input.email.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "city" to input.city.trim(),
                "address" to (input.address.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "age" to input.age.toLong(),
                "gender" to input.gender.label,
                "available" to input.available,
                "lastDonationDate" to (input.lastDonationDate.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "donationCount" to input.donationCount.toLong(),
                "notes" to (input.notes.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleAvailability(
        donorId: String,
        ownerUserId: String,
        available: Boolean
    ): Result<Unit> {
        var docPath = "users/${ownerUserId.ifBlank { auth.currentUser?.uid ?: "unauthenticated" }}/donors/$donorId"
        return try {
            require(donorId.isNotBlank()) { "Donor ID must not be blank." }
            val uid = requireUserId()
            val targetUid = ownerUserId.takeIf { it.isNotBlank() } ?: uid
            val docRef = db.collection("users").document(targetUid).collection("donors").document(donorId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "available" to available,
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

    suspend fun logDonationToday(
        donorId: String,
        ownerUserId: String,
        isoDate: String
    ): Result<Unit> {
        var docPath = "users/${ownerUserId.ifBlank { auth.currentUser?.uid ?: "unauthenticated" }}/donors/$donorId"
        return try {
            require(donorId.isNotBlank()) { "Donor ID must not be blank." }
            require(isoDate.isNotBlank() && isoDate.length <= 20) { "Invalid donation date." }
            val uid = requireUserId()
            val targetUid = ownerUserId.takeIf { it.isNotBlank() } ?: uid
            val docRef = db.collection("users").document(targetUid).collection("donors").document(donorId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "donationCount" to FieldValue.increment(1L),
                    "lastDonationDate" to isoDate,
                    "available" to false,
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

    suspend fun deleteDonor(
        donorId: String,
        ownerUserId: String
    ): Result<Unit> {
        var docPath = "users/${ownerUserId.ifBlank { auth.currentUser?.uid ?: "unauthenticated" }}/donors/$donorId"
        return try {
            require(donorId.isNotBlank()) { "Donor ID must not be blank." }
            val uid = requireUserId()
            val targetUid = ownerUserId.takeIf { it.isNotBlank() } ?: uid
            val docRef = db.collection("users").document(targetUid).collection("donors").document(donorId)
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

    companion object {
        const val ADMIN_EMAIL = "imabhimanyupatel@gmail.com"
    }
}
