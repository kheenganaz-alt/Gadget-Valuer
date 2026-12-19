package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GadgetScanDoc(
    @DocumentId val id: String = "",
    val gadgetName: String = "",
    val brand: String = "",
    val model: String = "",
    val category: String = "Phone",
    val estimatedSpecs: String = "",
    val confidenceScore: Int = 0,
    val ukUsedMin: Long = 0L,
    val ukUsedMax: Long = 0L,
    val fairlyUsedMin: Long = 0L,
    val fairlyUsedMax: Long = 0L,
    val marketTrend: String = "stable", // "rising", "stable", "falling"
    val conditionFactors: List<String> = emptyList(),
    val commonIssues: List<String> = emptyList(),
    val resaleAdvice: String = "",
    val similarAlternatives: List<String> = emptyList(),
    val localMarketAnalysis: String? = null,
    val screenVerificationTips: String? = null,
    val batteryInspectionTips: String? = null,
    val lockVerificationTips: String? = null,
    val standardRepairsWarning: String? = null,
    val physicalCondition: String = "UK Used (Good)",
    val adjustedMin: Long = 0L,
    val adjustedMax: Long = 0L,
    val thumbnailBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf<String, Any?>(
        "gadgetName" to gadgetName.take(140).ifBlank { "Unknown Gadget" },
        "brand" to brand.take(80).ifBlank { "Unknown" },
        "model" to model.take(140).ifBlank { gadgetName.take(140).ifBlank { "Unknown" } },
        "category" to if (category in NigerianStates.GADGET_CATEGORIES) category else "Other",
        "estimatedSpecs" to estimatedSpecs.take(600),
        "confidenceScore" to confidenceScore.coerceIn(0, 100),
        "ukUsedMin" to ukUsedMin.coerceIn(0L, 100_000_000L),
        "ukUsedMax" to ukUsedMax.coerceIn(ukUsedMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "fairlyUsedMin" to fairlyUsedMin.coerceIn(0L, 100_000_000L),
        "fairlyUsedMax" to fairlyUsedMax.coerceIn(fairlyUsedMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "marketTrend" to if (marketTrend in listOf("rising", "stable", "falling")) marketTrend else "stable",
        "conditionFactors" to conditionFactors.take(20),
        "commonIssues" to commonIssues.take(20),
        "resaleAdvice" to resaleAdvice.take(1500),
        "similarAlternatives" to similarAlternatives.take(15),
        "localMarketAnalysis" to localMarketAnalysis?.take(2000),
        "screenVerificationTips" to screenVerificationTips?.take(1500),
        "batteryInspectionTips" to batteryInspectionTips?.take(1500),
        "lockVerificationTips" to lockVerificationTips?.take(1500),
        "standardRepairsWarning" to standardRepairsWarning?.take(1500),
        "physicalCondition" to physicalCondition.take(80).ifBlank { "UK Used (Good)" },
        "adjustedMin" to adjustedMin.coerceIn(0L, 100_000_000L),
        "adjustedMax" to adjustedMax.coerceIn(adjustedMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "thumbnailBase64" to thumbnailBase64?.takeIf { it.length <= 200_000 },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ComparisonDoc(
    @DocumentId val id: String = "",
    val gadgetAName: String = "",
    val gadgetBName: String = "",
    val mode: String = "price_usage", // "price_usage" or "benchmark"
    val gadgetAUkMin: Long = 0L,
    val gadgetAUkMax: Long = 0L,
    val gadgetAFairlyMin: Long = 0L,
    val gadgetAFairlyMax: Long = 0L,
    val gadgetBUkMin: Long = 0L,
    val gadgetBUkMax: Long = 0L,
    val gadgetBFairlyMin: Long = 0L,
    val gadgetBFairlyMax: Long = 0L,
    val summary: String = "",
    val verdict: String = "",
    val detailRows: List<String> = emptyList(), // "Label||ValueA||ValueB"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "gadgetAName" to gadgetAName.take(140).ifBlank { "Device A" },
        "gadgetBName" to gadgetBName.take(140).ifBlank { "Device B" },
        "mode" to if (mode in listOf("price_usage", "benchmark")) mode else "price_usage",
        "gadgetAUkMin" to gadgetAUkMin.coerceIn(0L, 100_000_000L),
        "gadgetAUkMax" to gadgetAUkMax.coerceIn(gadgetAUkMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "gadgetAFairlyMin" to gadgetAFairlyMin.coerceIn(0L, 100_000_000L),
        "gadgetAFairlyMax" to gadgetAFairlyMax.coerceIn(gadgetAFairlyMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "gadgetBUkMin" to gadgetBUkMin.coerceIn(0L, 100_000_000L),
        "gadgetBUkMax" to gadgetBUkMax.coerceIn(gadgetBUkMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "gadgetBFairlyMin" to gadgetBFairlyMin.coerceIn(0L, 100_000_000L),
        "gadgetBFairlyMax" to gadgetBFairlyMax.coerceIn(gadgetBFairlyMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "summary" to summary.take(2000),
        "verdict" to verdict.take(1000),
        "detailRows" to detailRows.take(25),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class WatchlistItemDoc(
    @DocumentId val id: String = "",
    val gadgetName: String = "",
    val brand: String = "",
    val category: String = "Phone",
    val latestUkMin: Long = 0L,
    val latestUkMax: Long = 0L,
    val latestFairlyMin: Long = 0L,
    val latestFairlyMax: Long = 0L,
    val marketTrend: String = "stable",
    val pricePoints: List<String> = emptyList(), // "epochMs|ukMid|fairlyMid"
    val targetPriceNote: String? = null,
    val targetPriceNgn: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf<String, Any?>(
        "gadgetName" to gadgetName.take(140).ifBlank { "Unknown Gadget" },
        "brand" to brand.take(80).ifBlank { "Unknown" },
        "category" to if (category in NigerianStates.GADGET_CATEGORIES) category else "Other",
        "latestUkMin" to latestUkMin.coerceIn(0L, 100_000_000L),
        "latestUkMax" to latestUkMax.coerceIn(latestUkMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "latestFairlyMin" to latestFairlyMin.coerceIn(0L, 100_000_000L),
        "latestFairlyMax" to latestFairlyMax.coerceIn(latestFairlyMin.coerceIn(0L, 100_000_000L), 100_000_000L),
        "marketTrend" to if (marketTrend in listOf("rising", "stable", "falling")) marketTrend else "stable",
        "pricePoints" to pricePoints.takeLast(30),
        "targetPriceNote" to targetPriceNote?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
        "targetPriceNgn" to targetPriceNgn?.coerceIn(0L, 100_000_000L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ShopDoc(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val shopName: String = "",
    val ownerName: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val state: String = "Lagos",
    val city: String = "",
    val address: String = "",
    val categories: List<String> = emptyList(),
    val description: String? = null,
    val logoBase64: String? = null,
    val adminNote: String? = null,
    val hasVerificationDoc: Boolean = false,
    val status: String = "pending", // "pending", "approved", "rejected", "suspended"
    val verified: Boolean = false,
    val rating: Double = 4.5,
    val deliveryAvailable: Boolean = false,
    val openingHours: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf<String, Any?>(
        "ownerUid" to ownerUid,
        "shopName" to shopName.trim().take(120),
        "ownerName" to ownerName.trim().take(100),
        "phone" to phone.trim().take(30),
        "whatsapp" to whatsapp.trim().take(30),
        "state" to state.trim().take(50),
        "city" to city.trim().take(80),
        "address" to address.trim().take(250),
        "categories" to categories.take(10),
        "description" to description?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
        "logoBase64" to logoBase64?.takeIf { it.length <= 200_000 },
        "adminNote" to adminNote?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
        "hasVerificationDoc" to hasVerificationDoc,
        "status" to status,
        "verified" to verified,
        "rating" to rating.coerceIn(0.0, 5.0),
        "deliveryAvailable" to deliveryAvailable,
        "openingHours" to openingHours?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ShopVerificationDoc(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val email: String? = null,
    val verificationDocName: String? = null,
    val verificationDocBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopReviewDoc(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopReportDoc(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val shopName: String = "",
    val reporterUid: String = "",
    val reporterEmail: String = "",
    val reason: String = "",
    val details: String? = null,
    val status: String = "open", // "open", "resolved", "dismissed"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopListingDoc(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val shopName: String = "",
    val ownerUid: String = "",
    val title: String = "",
    val condition: String = "UK Used", // "UK Used", "Fairly Used", "Brand new"
    val priceNgn: Long = 0L,
    val notes: String? = null,
    val status: String = "pending", // "pending", "approved", "rejected", "sold"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopEditRequestDoc(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val shopName: String = "",
    val ownerUid: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val city: String = "",
    val address: String = "",
    val description: String? = null,
    val categories: List<String> = emptyList(),
    val status: String = "pending", // "pending", "approved", "rejected"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogDoc(
    @DocumentId val id: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val targetName: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotificationDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "info", // "shop_status", "listing_status", "edit_status", "info"
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteShopDoc(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val shopName: String = "",
    val state: String = "",
    val city: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteDealDoc(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val shopId: String = "",
    val shopName: String = "",
    val title: String = "",
    val condition: String = "UK Used",
    val priceNgn: Long = 0L,
    @ServerTimestamp val savedAt: Timestamp? = null
)

enum class ComparisonMode(val key: String, val title: String, val subtitle: String) {
    PRICE_USAGE(
        key = "price_usage",
        title = "Price & Usage",
        subtitle = "NGN value, best for students, business, gaming, content & durability"
    ),
    BENCHMARK(
        key = "benchmark",
        title = "Benchmark",
        subtitle = "Performance, chipset, year, RAM/storage, camera, battery & resale speed"
    );

    companion object {
        fun fromKey(raw: String): ComparisonMode =
            entries.firstOrNull { it.key == raw } ?: PRICE_USAGE
    }
}
