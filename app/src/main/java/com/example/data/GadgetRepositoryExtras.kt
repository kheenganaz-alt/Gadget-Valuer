package com.example.data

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

/**
 * Extended cloud repository backing Watchlist, Notifications, Audit Logs,
 * Shop Reviews, Buyer Reports, Featured Listings, and Storefront Edit Requests.
 */
class GadgetCommunityRepository(
    val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun isVerifiedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && GadgetRepository.isAdminEmail(user.email)
    }

    private fun checkAdmin() {
        check(isVerifiedAdmin()) { "Only authorized admin accounts can perform this action." }
    }

    // --- 1. WATCHLIST & PRICE HISTORY ---

    fun observeWatchlist(uid: String): Flow<List<WatchlistItemDoc>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/watchlist"
        emitAll(
            db.collection("users").document(uid).collection("watchlist")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WatchlistItemDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, uid)
                }
        )
    }

    suspend fun addToWatchlist(item: WatchlistItemDoc): Result<String> {
        return try {
            val uid = requireUid()
            val ref = db.collection("users").document(uid).collection("watchlist").document()
            ref.set(item.toCreateMap()).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/watchlist")
            Result.failure(e)
        }
    }

    suspend fun appendWatchlistPoint(
        watchId: String,
        ukMin: Long,
        ukMax: Long,
        fairlyMin: Long,
        fairlyMax: Long,
        trend: String,
        existingPoints: List<String>
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val safeUkMin = ukMin.coerceIn(0L, 100_000_000L)
            val safeUkMax = ukMax.coerceIn(safeUkMin, 100_000_000L)
            val safeFairlyMin = fairlyMin.coerceIn(0L, 100_000_000L)
            val safeFairlyMax = fairlyMax.coerceIn(safeFairlyMin, 100_000_000L)
            val ukMid = (safeUkMin + safeUkMax) / 2L
            val fairlyMid = (safeFairlyMin + safeFairlyMax) / 2L
            val updatedPoints = (existingPoints + "${System.currentTimeMillis()}|$ukMid|$fairlyMid").takeLast(30)
            val safeTrend = if (trend in listOf("rising", "stable", "falling")) trend else "stable"

            db.collection("users").document(uid).collection("watchlist").document(watchId).update(
                mapOf(
                    "latestUkMin" to safeUkMin,
                    "latestUkMax" to safeUkMax,
                    "latestFairlyMin" to safeFairlyMin,
                    "latestFairlyMax" to safeFairlyMax,
                    "marketTrend" to safeTrend,
                    "pricePoints" to updatedPoints,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/watchlist/$watchId")
            Result.failure(e)
        }
    }

    suspend fun updateWatchlistTargetPrice(watchId: String, targetPriceNgn: Long?): Result<Unit> {
        return try {
            val uid = requireUid()
            val cleanValue: Any = targetPriceNgn?.coerceIn(0L, 100_000_000L) ?: FieldValue.delete()
            db.collection("users").document(uid).collection("watchlist").document(watchId).update(
                mapOf(
                    "targetPriceNgn" to cleanValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/watchlist/$watchId")
            Result.failure(e)
        }
    }

    suspend fun deleteWatchlistItem(watchId: String): Result<Unit> {
        return try {
            val uid = requireUid()
            db.collection("users").document(uid).collection("watchlist").document(watchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/watchlist/$watchId")
            Result.failure(e)
        }
    }

    // --- 1B. FAVORITE SHOPS & DEALS ---

    fun observeFavoriteShops(uid: String): Flow<List<FavoriteShopDoc>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/favoriteShops"
        emitAll(
            db.collection("users").document(uid).collection("favoriteShops")
                .orderBy("savedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FavoriteShopDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, uid)
                }
        )
    }

    suspend fun toggleFavoriteShop(shop: ShopDoc, currentlySaved: Boolean): Result<Boolean> {
        return try {
            val uid = requireUid()
            val ref = db.collection("users").document(uid).collection("favoriteShops").document(shop.id)
            if (currentlySaved) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "shopId" to shop.id,
                        "shopName" to shop.shopName.take(120),
                        "state" to shop.state.take(50),
                        "city" to shop.city.take(80),
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/favoriteShops/${shop.id}")
            Result.failure(e)
        }
    }

    fun observeFavoriteDeals(uid: String): Flow<List<FavoriteDealDoc>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/favoriteDeals"
        emitAll(
            db.collection("users").document(uid).collection("favoriteDeals")
                .orderBy("savedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FavoriteDealDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, uid)
                }
        )
    }

    suspend fun toggleFavoriteDeal(deal: ShopListingDoc, currentlySaved: Boolean): Result<Boolean> {
        return try {
            val uid = requireUid()
            val ref = db.collection("users").document(uid).collection("favoriteDeals").document(deal.id)
            if (currentlySaved) {
                ref.delete().await()
                Result.success(false)
            } else {
                val safeCondition = if (deal.condition in listOf("UK Used", "Fairly Used", "Brand new")) deal.condition else "UK Used"
                ref.set(
                    mapOf(
                        "listingId" to deal.id,
                        "shopId" to deal.shopId.take(128),
                        "shopName" to deal.shopName.take(120),
                        "title" to deal.title.take(120),
                        "condition" to safeCondition,
                        "priceNgn" to deal.priceNgn.coerceIn(1_000L, 100_000_000L),
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/favoriteDeals/${deal.id}")
            Result.failure(e)
        }
    }

    // --- 2. CLOUD NOTIFICATIONS ---

    fun observeNotifications(uid: String): Flow<List<AppNotificationDoc>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AppNotificationDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, uid)
                }
        )
    }

    suspend fun sendNotificationAsAdmin(
        targetUid: String,
        title: String,
        message: String,
        category: String = "shop_status"
    ): Result<Unit> {
        return try {
            checkAdmin()
            val ref = db.collection("users").document(targetUid).collection("notifications").document()
            ref.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(500),
                    "category" to if (category in listOf("shop_status", "listing_status", "edit_status", "info")) category else "info",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$targetUid/notifications")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        return try {
            val uid = requireUid()
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/notifications/$notifId")
            Result.failure(e)
        }
    }

    // --- 3. ADMIN AUDIT LOG ---

    fun observeAuditLogs(uid: String): Flow<List<AuditLogDoc>> = flow {
        if (!isVerifiedAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("auditLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AuditLogDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "auditLogs", uid)
                }
        )
    }

    suspend fun writeAuditLog(
        action: String,
        targetType: String,
        targetId: String,
        targetName: String,
        note: String? = null
    ) {
        try {
            if (!isVerifiedAdmin()) return
            val ref = db.collection("auditLogs").document()
            val actorEmail = auth.currentUser?.email?.trim()?.lowercase()
                ?.takeIf { GadgetRepository.isAdminEmail(it) }
                ?: GadgetRepository.ADMIN_EMAIL
            val payload = mapOf<String, Any?>(
                "adminEmail" to actorEmail,
                "action" to action.trim().take(60),
                "targetType" to targetType.trim().take(40),
                "targetId" to targetId.trim().take(128),
                "targetName" to targetName.trim().take(140),
                "note" to note?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            ref.set(payload).await()
        } catch (_: Exception) {
            // Audit log write shouldn't crash primary moderation UX if transient
        }
    }

    suspend fun moderateShopWithReason(
        shop: ShopDoc,
        newStatus: String,
        verified: Boolean,
        reason: String?
    ): Result<Unit> {
        return try {
            requireUid()
            checkAdmin()
            val cleanNote = reason?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val update = mutableMapOf<String, Any>(
                "status" to newStatus,
                "verified" to verified,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNote != null) update["adminNote"] = cleanNote
            db.collection("shops").document(shop.id).update(update).await()

            val actionLabel = when (newStatus) {
                "approved" -> "Approved & Verified"
                "rejected" -> "Rejected"
                "suspended" -> "Suspended"
                else -> "Updated ($newStatus)"
            }
            writeAuditLog(actionLabel, "shop", shop.id, shop.shopName, cleanNote)

            if (shop.ownerUid.isNotBlank()) {
                val msg = buildString {
                    append("${shop.shopName} is now ${newStatus.replaceFirstChar { it.uppercase() }}.")
                    if (!cleanNote.isNullOrBlank()) append(" Note: $cleanNote")
                }
                sendNotificationAsAdmin(
                    targetUid = shop.ownerUid,
                    title = "Shop Status: ${newStatus.replaceFirstChar { it.uppercase() }}",
                    message = msg,
                    category = "shop_status"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shops/${shop.id}")
            Result.failure(e)
        }
    }

    // --- 4. SHOP REVIEWS & BUYER REPORTS ---

    fun observeShopReviews(shopId: String): Flow<List<ShopReviewDoc>> = flow {
        val uid = requireUid()
        val path = "shops/$shopId/reviews"
        emitAll(
            db.collection("shops").document(shopId).collection("reviews")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopReviewDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, uid)
                }
        )
    }

    /** Computes live (averageRating, reviewCount) per shopId via read-only collectionGroup("reviews"). */
    fun observeAllReviewStats(uid: String): Flow<Map<String, Pair<Double, Int>>> = flow {
        require(uid.isNotBlank())
        emitAll(
            db.collectionGroup("reviews")
                .snapshots()
                .map { snap ->
                    val grouped = mutableMapOf<String, MutableList<Int>>()
                    snap.documents.forEach { doc ->
                        val shopId = doc.reference.parent.parent?.id ?: return@forEach
                        val rating = (doc.getLong("rating") ?: return@forEach).toInt().coerceIn(1, 5)
                        grouped.getOrPut(shopId) { mutableListOf() }.add(rating)
                    }
                    grouped.mapValues { (_, ratings) ->
                        ratings.average() to ratings.size
                    }
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "reviews(group)", uid)
                }
        )
    }

    suspend fun submitShopReview(shopId: String, rating: Int, comment: String): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Please sign in first.")
            val ref = db.collection("shops").document(shopId).collection("reviews").document(user.uid)
            val existing = ref.get().await()
            val name = (user.displayName?.takeIf { it.isNotBlank() } ?: "Verified Buyer").take(100)
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "authorName" to name,
                        "rating" to rating.coerceIn(1, 5),
                        "comment" to comment.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "authorUid" to user.uid,
                        "authorName" to name,
                        "rating" to rating.coerceIn(1, 5),
                        "comment" to comment.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "shops/$shopId/reviews")
            Result.failure(e)
        }
    }

    suspend fun deleteShopReview(shopId: String, reviewId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("shops").document(shopId).collection("reviews").document(reviewId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "shops/$shopId/reviews/$reviewId")
            Result.failure(e)
        }
    }

    suspend fun submitShopReport(shop: ShopDoc, reason: String, details: String?): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Please sign in first.")
            val ref = db.collection("shopReports").document()
            val payload = mapOf<String, Any?>(
                "shopId" to shop.id,
                "shopName" to shop.shopName.take(140),
                "reporterUid" to user.uid,
                "reporterEmail" to (user.email ?: "buyer@gadgetvaluer.ng").take(150),
                "reason" to reason.trim().take(80),
                "details" to details?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shopReports")
            Result.failure(e)
        }
    }

    fun observeAllReportsForAdmin(uid: String): Flow<List<ShopReportDoc>> = flow {
        if (!isVerifiedAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("shopReports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopReportDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "shopReports", uid)
                }
        )
    }

    suspend fun updateReportStatus(report: ShopReportDoc, newStatus: String): Result<Unit> {
        return try {
            checkAdmin()
            db.collection("shopReports").document(report.id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("Report $newStatus", "report", report.id, report.shopName, report.reason)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shopReports/${report.id}")
            Result.failure(e)
        }
    }

    // --- 5. FEATURED STOCK LISTINGS ---

    fun observeApprovedListings(shopId: String): Flow<List<ShopListingDoc>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("shops").document(shopId).collection("listings")
                .whereEqualTo("status", "approved")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopListingDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "shops/$shopId/listings", uid)
                }
        )
    }

    fun observeAllApprovedListingsForFeed(uid: String): Flow<List<ShopListingDoc>> = flow {
        require(uid.isNotBlank())
        emitAll(
            db.collectionGroup("listings")
                .whereEqualTo("status", "approved")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopListingDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "listings(approved)", uid)
                }
        )
    }

    fun observeMyShopListings(shopId: String, ownerUid: String): Flow<List<ShopListingDoc>> = flow {
        require(shopId.isNotBlank() && ownerUid.isNotBlank())
        emitAll(
            db.collection("shops").document(shopId).collection("listings")
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopListingDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "shops/$shopId/listings(mine)", ownerUid)
                }
        )
    }

    suspend fun markListingSold(shopId: String, listingId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("shops").document(shopId).collection("listings").document(listingId)
                .update(
                    mapOf(
                        "status" to "sold",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shops/$shopId/listings/$listingId")
            Result.failure(e)
        }
    }

    suspend fun deleteListing(shopId: String, listingId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("shops").document(shopId).collection("listings").document(listingId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "shops/$shopId/listings/$listingId")
            Result.failure(e)
        }
    }

    fun observeAllListingsForAdmin(uid: String): Flow<List<ShopListingDoc>> = flow {
        if (!isVerifiedAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collectionGroup("listings")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopListingDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "listings(group)", uid)
                }
        )
    }

    suspend fun submitShopListing(
        shop: ShopDoc,
        title: String,
        condition: String,
        priceNgn: Long,
        notes: String?
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val ref = db.collection("shops").document(shop.id).collection("listings").document()
            val payload = mapOf<String, Any?>(
                "shopId" to shop.id,
                "shopName" to shop.shopName.take(120),
                "ownerUid" to uid,
                "title" to title.trim().take(120),
                "condition" to if (condition in listOf("UK Used", "Fairly Used", "Brand new")) condition else "UK Used",
                "priceNgn" to priceNgn.coerceIn(1_000L, 100_000_000L),
                "notes" to notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shops/${shop.id}/listings")
            Result.failure(e)
        }
    }

    suspend fun moderateListing(listing: ShopListingDoc, newStatus: String): Result<Unit> {
        return try {
            checkAdmin()
            db.collection("shops").document(listing.shopId).collection("listings").document(listing.id)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            writeAuditLog("Listing $newStatus", "listing", listing.id, "${listing.shopName}: ${listing.title}")
            sendNotificationAsAdmin(
                targetUid = listing.ownerUid,
                title = "Spotlight Item ${newStatus.replaceFirstChar { it.uppercase() }}",
                message = "Your featured item \"${listing.title}\" for ${listing.shopName} was $newStatus.",
                category = "listing_status"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shops/${listing.shopId}/listings/${listing.id}")
            Result.failure(e)
        }
    }

    // --- 6. STOREFRONT EDIT REQUESTS ---

    fun observeAllEditRequestsForAdmin(uid: String): Flow<List<ShopEditRequestDoc>> = flow {
        if (!isVerifiedAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collectionGroup("editRequests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopEditRequestDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, "editRequests(group)", uid)
                }
        )
    }

    suspend fun submitEditRequest(
        shop: ShopDoc,
        phone: String,
        whatsapp: String,
        city: String,
        address: String,
        description: String?,
        categories: List<String>
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val ref = db.collection("shops").document(shop.id).collection("editRequests").document()
            val payload = mapOf<String, Any?>(
                "shopId" to shop.id,
                "shopName" to shop.shopName.take(120),
                "ownerUid" to uid,
                "phone" to phone.trim().take(30),
                "whatsapp" to whatsapp.trim().take(30),
                "city" to city.trim().take(80),
                "address" to address.trim().take(250),
                "description" to description?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
                "categories" to categories.take(10),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shops/${shop.id}/editRequests")
            Result.failure(e)
        }
    }

    suspend fun reviewEditRequest(req: ShopEditRequestDoc, approve: Boolean): Result<Unit> {
        return try {
            checkAdmin()
            val batch = db.batch()
            val reqRef = db.collection("shops").document(req.shopId).collection("editRequests").document(req.id)
            batch.update(
                reqRef,
                mapOf(
                    "status" to if (approve) "approved" else "rejected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve) {
                val shopRef = db.collection("shops").document(req.shopId)
                val shopUpdate = mutableMapOf<String, Any>(
                    "phone" to req.phone,
                    "whatsapp" to req.whatsapp,
                    "city" to req.city,
                    "address" to req.address,
                    "categories" to req.categories,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!req.description.isNullOrBlank()) shopUpdate["description"] = req.description
                batch.update(shopRef, shopUpdate)
            }
            batch.commit().await()

            val decision = if (approve) "approved" else "rejected"
            writeAuditLog("Edit Request $decision", "edit_request", req.id, req.shopName)
            sendNotificationAsAdmin(
                targetUid = req.ownerUid,
                title = "Storefront Edit ${decision.replaceFirstChar { it.uppercase() }}",
                message = "Your update request for ${req.shopName} was $decision.",
                category = "edit_status"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shops/${req.shopId}/editRequests/${req.id}")
            Result.failure(e)
        }
    }

    private fun rethrowOrLog(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }
}
