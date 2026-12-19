package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GadgetRepository(val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun currentUserId(): String? = auth.currentUser?.uid

    companion object {
        const val ADMIN_EMAIL = "kheenganaz@gmail.com"
        val ADMIN_EMAILS = setOf("kheenganaz@gmail.com", "kheenganaz05@gmail.com")

        fun isAdminEmail(email: String?): Boolean =
            email?.trim()?.lowercase() in ADMIN_EMAILS
    }

    fun isVerifiedAdminUser(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && isAdminEmail(user.email)
    }

    suspend fun checkIsAdmin(): Boolean = isVerifiedAdminUser()

    suspend fun upsertUserProfile(): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("User not signed in.")
            val uid = user.uid
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Gadget Valuer User").take(100)
            val email = (user.email?.takeIf { it.isNotBlank() } ?: "user@example.com").take(150)
            val photoUrl = user.photoUrl?.toString()?.take(500)

            if (!existing.exists()) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            } else {
                val updateMap = mapOf<String, Any?>(
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- SCAN HISTORY (owner-scoped subcollection) ---

    fun observeUserScans(uid: String): Flow<List<GadgetScanDoc>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/scans"
        emitAll(
            db.collection("users").document(uid).collection("scans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GadgetScanDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveScan(scan: GadgetScanDoc): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scans"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("scans").document()
            docPath = docRef.path
            docRef.set(scan.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateScanCondition(
        scanId: String,
        condition: String,
        adjustedMin: Long,
        adjustedMax: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scans/$scanId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("scans").document(scanId)
            docPath = docRef.path
            val safeMin = adjustedMin.coerceIn(0L, 100_000_000L)
            val safeMax = adjustedMax.coerceIn(safeMin, 100_000_000L)
            docRef.update(
                mapOf(
                    "physicalCondition" to condition.take(80).ifBlank { "UK Used (Good)" },
                    "adjustedMin" to safeMin,
                    "adjustedMax" to safeMax,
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

    suspend fun deleteScan(scanId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scans/$scanId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("scans").document(scanId)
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

    suspend fun clearAllScans(scanIds: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val collection = db.collection("users").document(uid).collection("scans")
            scanIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(collection.document(id)) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/scans")
            Result.failure(e)
        }
    }

    // --- COMPARISONS (owner-scoped subcollection) ---

    fun observeComparisons(uid: String): Flow<List<ComparisonDoc>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/comparisons"
        emitAll(
            db.collection("users").document(uid).collection("comparisons")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ComparisonDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveComparison(comparison: ComparisonDoc): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/comparisons"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("comparisons").document()
            docPath = docRef.path
            docRef.set(comparison.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComparison(comparisonId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/comparisons/$comparisonId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("comparisons").document(comparisonId)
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

    // --- SHOPS DIRECTORY (state-filtered, approved-only for public) ---

    fun observeApprovedShopsByState(state: String): Flow<List<ShopDoc>> = flow {
        val uid = requireUserId()
        val path = "shops"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "approved")
                .whereEqualTo("state", state)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShopDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.rating }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllApprovedShops(): Flow<List<ShopDoc>> = flow {
        val uid = requireUserId()
        val path = "shops"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "approved")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShopDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.shopName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyShops(uid: String): Flow<List<ShopDoc>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "shops"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShopDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllShopsForAdmin(uid: String): Flow<List<ShopDoc>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        if (!isVerifiedAdminUser()) {
            emit(emptyList())
            return@flow
        }
        val path = "shops"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShopDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitShopApplication(
        shopName: String,
        ownerName: String,
        phone: String,
        whatsapp: String,
        email: String?,
        state: String,
        city: String,
        address: String,
        categories: List<String>,
        description: String?,
        logoBase64: String?,
        verificationDocName: String?,
        verificationDocBase64: String?
    ): Result<String> {
        var docPath = "shops"
        return try {
            val uid = requireUserId()
            val shopRef = db.collection("shops").document()
            docPath = shopRef.path

            val hasDoc = !verificationDocBase64.isNullOrBlank()
            val shop = ShopDoc(
                ownerUid = uid,
                shopName = shopName,
                ownerName = ownerName,
                phone = phone,
                whatsapp = whatsapp,
                state = state,
                city = city,
                address = address,
                categories = categories,
                description = description,
                logoBase64 = logoBase64,
                hasVerificationDoc = hasDoc,
                status = "pending",
                verified = false,
                rating = 4.5
            )
            val batch = db.batch()
            batch.set(shopRef, shop.toCreateMap())

            val cleanedEmail = email?.trim()?.take(150)?.takeIf { it.isNotEmpty() }
            if (cleanedEmail != null || hasDoc) {
                val privateRef = shopRef.collection("private").document("verification")
                val privatePayload = mapOf<String, Any?>(
                    "ownerUid" to uid,
                    "email" to cleanedEmail,
                    "verificationDocName" to verificationDocName?.take(150),
                    "verificationDocBase64" to verificationDocBase64?.takeIf { it.length <= 350_000 },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                batch.set(privateRef, privatePayload)
            }

            batch.commit().await()
            Result.success(shopRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchShopVerification(shopId: String): Result<ShopVerificationDoc?> {
        val docPath = "shops/$shopId/private/verification"
        return try {
            requireUserId()
            val doc = db.document(docPath).get().await()
            if (!doc.exists()) {
                Result.success(null)
            } else {
                Result.success(
                    doc.toObject(
                        ShopVerificationDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun moderateShopStatus(
        shopId: String,
        newStatus: String,
        verified: Boolean
    ): Result<Unit> {
        val docPath = "shops/$shopId"
        return try {
            requireUserId()
            check(isVerifiedAdminUser()) { "Only authorized admin accounts can moderate shops." }
            require(newStatus in listOf("pending", "approved", "rejected", "suspended"))
            db.document(docPath).update(
                mapOf(
                    "status" to newStatus,
                    "verified" to verified,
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

    suspend fun updateShopState(shopId: String, newState: String): Result<Unit> {
        val docPath = "shops/$shopId"
        return try {
            requireUserId()
            check(isVerifiedAdminUser()) { "Only authorized admin accounts can change shop state." }
            db.document(docPath).update(
                mapOf(
                    "state" to newState.trim().take(50),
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

    suspend fun deleteShop(shopId: String): Result<Unit> {
        val docPath = "shops/$shopId"
        return try {
            requireUserId()
            val privateRef = db.collection("shops").document(shopId).collection("private").document("verification")
            try {
                privateRef.delete().await()
            } catch (_: Exception) {
                // Private verification doc may not exist.
            }
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterShopsAsAdmin(): Result<Int> {
        return try {
            val uid = requireUserId()
            check(isVerifiedAdminUser()) { "Only authorized admin accounts can seed starter shops." }
            val starters = listOf(
                ShopDoc(
                    ownerUid = uid,
                    shopName = "Slot Systems Hub",
                    ownerName = "Nnamdi Eze",
                    phone = "+2348030001010",
                    whatsapp = "+2348030001010",
                    state = "Lagos",
                    city = "Ikeja Computer Village",
                    address = "12 Ola Ayeni Street, Ikeja, Lagos",
                    categories = listOf("Phones", "Laptops", "Accessories", "Repairs", "UK Used", "Brand new"),
                    description = "Verified retail hub for buyers and sellers across Lagos.",
                    hasVerificationDoc = false,
                    status = "approved",
                    verified = true,
                    rating = 4.8
                ),
                ShopDoc(
                    ownerUid = uid,
                    shopName = "MicroStation Tech Plaza",
                    ownerName = "Uche Okonkwo",
                    phone = "+2348020002020",
                    whatsapp = "+2348020002020",
                    state = "FCT (Abuja)",
                    city = "Wuse II",
                    address = "Suite B10, Central Tech Galleria, Wuse II",
                    categories = listOf("Laptops", "Phones", "Accessories", "UK Used", "Brand new"),
                    description = "Trusted Abuja laptop and flagship phone dealers.",
                    hasVerificationDoc = false,
                    status = "approved",
                    verified = true,
                    rating = 4.7
                ),
                ShopDoc(
                    ownerUid = uid,
                    shopName = "Garden City Digital Hub",
                    ownerName = "Chika Briggs",
                    phone = "+2348090003030",
                    whatsapp = "+2348090003030",
                    state = "Rivers",
                    city = "Port Harcourt",
                    address = "Shop 4, Garrison Digital Plaza, Aba Road",
                    categories = listOf("Phones", "Accessories", "UK Used", "Fairly Used"),
                    description = "Open-market valuations, clean UK Used phones and repairs.",
                    hasVerificationDoc = false,
                    status = "approved",
                    verified = true,
                    rating = 4.6
                ),
                ShopDoc(
                    ownerUid = uid,
                    shopName = "Bosso Tech Corner",
                    ownerName = "Musa Ibrahim",
                    phone = "+2348060004040",
                    whatsapp = "+2348060004040",
                    state = "Niger",
                    city = "Minna",
                    address = "14 Bosso Road, opposite Mobil Station, Minna",
                    categories = listOf("Phones", "Laptops", "Repairs", "Fairly Used", "UK Used"),
                    description = "Serving Minna buyers, sellers and students with tested gadgets.",
                    hasVerificationDoc = false,
                    status = "approved",
                    verified = true,
                    rating = 4.5
                )
            )
            val batch = db.batch()
            starters.forEach { shop ->
                val ref = db.collection("shops").document()
                batch.set(ref, shop.toCreateMap())
            }
            batch.commit().await()
            Result.success(starters.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "shops")
            Result.failure(e)
        }
    }
}
