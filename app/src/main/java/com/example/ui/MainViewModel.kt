package com.example.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.GadgetAiService
import com.example.ai.GadgetComparisonResult
import com.example.ai.GadgetValuationResult
import com.example.data.AppNotificationDoc
import com.example.data.AuditLogDoc
import com.example.data.ComparisonDoc
import com.example.data.ComparisonMode
import com.example.data.FavoriteDealDoc
import com.example.data.FavoriteShopDoc
import com.example.data.GadgetCommunityRepository
import com.example.data.GadgetRepository
import com.example.data.GadgetScanDoc
import com.example.data.ShopDoc
import com.example.data.ShopEditRequestDoc
import com.example.data.ShopListingDoc
import com.example.data.ShopReportDoc
import com.example.data.ShopReviewDoc
import com.example.data.ShopVerificationDoc
import com.example.data.WatchlistItemDoc
import com.example.ui.components.encodeBitmapThumbnailBase64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

object AppRoutes {
    const val SCAN = "scan"
    const val CAMERA = "camera"
    const val PREVIEW = "preview"
    const val RESULT = "result"
    const val COMPARE = "compare"
    const val SHOPS = "shops"
    const val SHOP_REGISTER = "shop_register"
    const val HISTORY = "history"
    const val SCAN_DETAIL = "scan_detail"
    const val ACCOUNT = "account"
    const val ADMIN_PORTAL = "admin_portal"

    val TOP_LEVEL_TABS = listOf(SCAN, COMPARE, SHOPS, HISTORY, ACCOUNT)
}

sealed interface ValuationUiState {
    data object Idle : ValuationUiState
    data class Loading(val label: String = "Analyzing gadget...") : ValuationUiState
    data class Success(val result: GadgetValuationResult) : ValuationUiState
    data class Error(val message: String) : ValuationUiState
}

sealed interface ComparisonUiState {
    data object Idle : ComparisonUiState
    data object Loading : ComparisonUiState
    data class Success(val result: GadgetComparisonResult) : ComparisonUiState
    data class Error(val message: String) : ComparisonUiState
}

data class ConditionAdjustmentState(
    val selectedCondition: String = "UK Used (Clean)",
    val hasOriginalCharger: Boolean = true,
    val hasReceipt: Boolean = false,
    val screenIntact: Boolean = true,
    val batteryNormal: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: GadgetRepository,
    private val communityRepository: GadgetCommunityRepository,
    private val aiService: GadgetAiService,
    private val currentUserId: String
) : ViewModel() {

    // --- Navigation ---
    private val backStack = mutableListOf(AppRoutes.SCAN)
    private val _currentRoute = MutableStateFlow(AppRoutes.SCAN)
    val currentRoute: StateFlow<String> = _currentRoute.asStateFlow()

    fun switchTab(route: String) {
        if (route !in AppRoutes.TOP_LEVEL_TABS) return
        backStack.clear()
        backStack.add(route)
        _currentRoute.value = route
    }

    fun navigateTo(route: String) {
        if (route == AppRoutes.ADMIN_PORTAL && !_isAdmin.value) {
            emitMessage("Admin Portal is restricted to the authorized administrator account.")
            return
        }
        if (_currentRoute.value == route) return
        backStack.add(route)
        _currentRoute.value = route
    }

    fun popBack(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        _currentRoute.value = backStack.last()
        return true
    }

    // --- Snackbar & Target Alert Events ---
    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _targetHitEvents = MutableSharedFlow<Pair<String, Long>>(extraBufferCapacity = 4)
    val targetHitEvents: SharedFlow<Pair<String, Long>> = _targetHitEvents.asSharedFlow()

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    // --- Admin State (strictly single verified email) ---
    private val _isAdmin = MutableStateFlow(repository.isVerifiedAdminUser())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    // --- Scan & Valuation State ---
    private val _capturedBitmap = MutableStateFlow<Bitmap?>(null)
    val capturedBitmap: StateFlow<Bitmap?> = _capturedBitmap.asStateFlow()

    private val _categoryHint = MutableStateFlow("Auto")
    val categoryHint: StateFlow<String> = _categoryHint.asStateFlow()

    private val _modelHint = MutableStateFlow("")
    val modelHint: StateFlow<String> = _modelHint.asStateFlow()

    private val _valuationUiState = MutableStateFlow<ValuationUiState>(ValuationUiState.Idle)
    val valuationUiState: StateFlow<ValuationUiState> = _valuationUiState.asStateFlow()

    private val _conditionState = MutableStateFlow(ConditionAdjustmentState())
    val conditionState: StateFlow<ConditionAdjustmentState> = _conditionState.asStateFlow()

    private val _isSavingScan = MutableStateFlow(false)
    val isSavingScan: StateFlow<Boolean> = _isSavingScan.asStateFlow()

    private val _lastSavedScanId = MutableStateFlow<String?>(null)
    val lastSavedScanId: StateFlow<String?> = _lastSavedScanId.asStateFlow()

    private val _isRefreshingWatchId = MutableStateFlow<String?>(null)
    val isRefreshingWatchId: StateFlow<String?> = _isRefreshingWatchId.asStateFlow()

    // --- Compare State ---
    private val _compareMode = MutableStateFlow(ComparisonMode.PRICE_USAGE)
    val compareMode: StateFlow<ComparisonMode> = _compareMode.asStateFlow()

    private val _compareDeviceA = MutableStateFlow("")
    val compareDeviceA: StateFlow<String> = _compareDeviceA.asStateFlow()

    private val _compareDeviceB = MutableStateFlow("")
    val compareDeviceB: StateFlow<String> = _compareDeviceB.asStateFlow()

    private val _comparisonUiState = MutableStateFlow<ComparisonUiState>(ComparisonUiState.Idle)
    val comparisonUiState: StateFlow<ComparisonUiState> = _comparisonUiState.asStateFlow()

    // --- Shops State ---
    private val _selectedState = MutableStateFlow("Lagos")
    val selectedState: StateFlow<String> = _selectedState.asStateFlow()

    private val _selectedShopCategory = MutableStateFlow("All")
    val selectedShopCategory: StateFlow<String> = _selectedShopCategory.asStateFlow()

    private val _isSubmittingShop = MutableStateFlow(false)
    val isSubmittingShop: StateFlow<Boolean> = _isSubmittingShop.asStateFlow()

    private val _shopVerificationCache = MutableStateFlow<Map<String, ShopVerificationDoc?>>(emptyMap())
    val shopVerificationCache: StateFlow<Map<String, ShopVerificationDoc?>> = _shopVerificationCache.asStateFlow()

    private val _activeShopId = MutableStateFlow<String?>(null)
    val activeShopReviews: StateFlow<List<ShopReviewDoc>> = _activeShopId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else communityRepository.observeShopReviews(id).catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeShopListings: StateFlow<List<ShopListingDoc>> = _activeShopId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else communityRepository.observeApprovedListings(id).catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- History Detail State ---
    private val _selectedScanDetail = MutableStateFlow<GadgetScanDoc?>(null)
    val selectedScanDetail: StateFlow<GadgetScanDoc?> = _selectedScanDetail.asStateFlow()

    // --- Reactive Cloud Streams ---
    val scansHistory: StateFlow<List<GadgetScanDoc>> = repository.observeUserScans(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchlist: StateFlow<List<WatchlistItemDoc>> = communityRepository.observeWatchlist(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<AppNotificationDoc>> = communityRepository.observeNotifications(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val comparisonsHistory: StateFlow<List<ComparisonDoc>> = repository.observeComparisons(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val approvedShopsByState: StateFlow<List<ShopDoc>> = _selectedState
        .flatMapLatest { state ->
            repository.observeApprovedShopsByState(state)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allApprovedShops: StateFlow<List<ShopDoc>> = repository.observeAllApprovedShops()
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allApprovedDeals: StateFlow<List<ShopListingDoc>> = communityRepository.observeAllApprovedListingsForFeed(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shopReviewStats: StateFlow<Map<String, Pair<Double, Int>>> = communityRepository.observeAllReviewStats(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val favoriteShops: StateFlow<List<FavoriteShopDoc>> = communityRepository.observeFavoriteShops(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteShopIds: StateFlow<Set<String>> = favoriteShops
        .map { list -> list.map { it.shopId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val favoriteDeals: StateFlow<List<FavoriteDealDoc>> = communityRepository.observeFavoriteDeals(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteDealIds: StateFlow<Set<String>> = favoriteDeals
        .map { list -> list.map { it.listingId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _managedShopId = MutableStateFlow<String?>(null)
    val sellerListings: StateFlow<List<ShopListingDoc>> = _managedShopId
        .flatMapLatest { shopId ->
            if (shopId.isNullOrBlank()) flowOf(emptyList())
            else communityRepository.observeMyShopListings(shopId, currentUserId)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myShops: StateFlow<List<ShopDoc>> = repository.observeMyShops(currentUserId)
        .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allShopsForAdmin: StateFlow<List<ShopDoc>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeAllShopsForAdmin(currentUserId)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReportsForAdmin: StateFlow<List<ShopReportDoc>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else communityRepository.observeAllReportsForAdmin(currentUserId)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allListingsForAdmin: StateFlow<List<ShopListingDoc>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else communityRepository.observeAllListingsForAdmin(currentUserId)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allEditRequestsForAdmin: StateFlow<List<ShopEditRequestDoc>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else communityRepository.observeAllEditRequestsForAdmin(currentUserId)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogsForAdmin: StateFlow<List<AuditLogDoc>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else communityRepository.observeAuditLogs(currentUserId)
                .catch { e -> if (e is CancellationException) throw e; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingAdminCount: StateFlow<Int> = combine(
        allShopsForAdmin,
        allReportsForAdmin,
        allListingsForAdmin,
        allEditRequestsForAdmin
    ) { shops, reports, listings, edits ->
        shops.count { it.status.equals("pending", true) } +
            reports.count { it.status.equals("open", true) } +
            listings.count { it.status.equals("pending", true) } +
            edits.count { it.status.equals("pending", true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            repository.upsertUserProfile()
            _isAdmin.value = repository.checkIsAdmin()
        }
    }

    // --- Scan / Valuation Actions ---
    fun onPhotoCaptured(bitmap: Bitmap) {
        _capturedBitmap.value = bitmap
        _modelHint.value = ""
        _lastSavedScanId.value = null
        navigateTo(AppRoutes.PREVIEW)
    }

    fun updateCategoryHint(category: String) { _categoryHint.value = category }
    fun updateModelHint(hint: String) { _modelHint.value = hint }

    fun analyzeCurrentPhoto() {
        val bitmap = _capturedBitmap.value
        val hint = _modelHint.value.trim()
        val category = _categoryHint.value
        if (bitmap == null && hint.isBlank()) {
            emitMessage("Please capture a photo or enter a gadget name.")
            return
        }
        _conditionState.value = ConditionAdjustmentState()
        _lastSavedScanId.value = null
        navigateTo(AppRoutes.RESULT)
        runValuation(hint, category, bitmap)
    }

    fun analyzeByName(query: String, categoryHint: String = "Auto") {
        val cleaned = query.trim()
        if (cleaned.isBlank()) {
            emitMessage("Enter a gadget name or model to value.")
            return
        }
        _capturedBitmap.value = null
        _modelHint.value = cleaned
        _categoryHint.value = categoryHint
        _conditionState.value = ConditionAdjustmentState()
        _lastSavedScanId.value = null
        navigateTo(AppRoutes.RESULT)
        runValuation(cleaned, categoryHint, null)
    }

    fun retryCurrentValuation() {
        runValuation(_modelHint.value.trim(), _categoryHint.value, _capturedBitmap.value)
    }

    private fun runValuation(hintText: String, categoryHint: String, bitmap: Bitmap?) {
        viewModelScope.launch {
            _valuationUiState.value = ValuationUiState.Loading(
                if (bitmap != null) "Identifying gadget & Nigerian prices..." else "Checking Nigerian market value..."
            )
            try {
                val result = aiService.analyzeGadget(hintText, categoryHint, bitmap)
                _valuationUiState.value = ValuationUiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not reach valuation AI. Check your connection and try again."
                _valuationUiState.value = ValuationUiState.Error(msg)
            }
        }
    }

    fun updateCondition(condition: String) { _conditionState.value = _conditionState.value.copy(selectedCondition = condition) }
    fun toggleCharger(value: Boolean) { _conditionState.value = _conditionState.value.copy(hasOriginalCharger = value) }
    fun toggleReceipt(value: Boolean) { _conditionState.value = _conditionState.value.copy(hasReceipt = value) }
    fun toggleScreenIntact(value: Boolean) { _conditionState.value = _conditionState.value.copy(screenIntact = value) }
    fun toggleBatteryNormal(value: Boolean) { _conditionState.value = _conditionState.value.copy(batteryNormal = value) }

    fun computeAdjustedRange(result: GadgetValuationResult, state: ConditionAdjustmentState): Pair<Long, Long> {
        val baseMin = if (state.selectedCondition.startsWith("Fairly")) result.fairlyUsedMin else result.ukUsedMin
        val baseMax = if (state.selectedCondition.startsWith("Fairly")) result.fairlyUsedMax else result.ukUsedMax
        var factor = when (state.selectedCondition) {
            "UK Used (Clean)" -> 1.03
            "UK Used (Good)" -> 0.96
            else -> 1.0
        }
        if (state.hasOriginalCharger) factor += 0.03
        if (state.hasReceipt) factor += 0.03
        if (!state.screenIntact) factor -= 0.22
        if (!state.batteryNormal) factor -= 0.12
        factor = factor.coerceIn(0.45, 1.15)
        val adjMin = (baseMin * factor).roundToLong().coerceAtLeast(1_000L)
        val adjMax = (baseMax * factor).roundToLong().coerceAtLeast(adjMin)
        return adjMin to adjMax
    }

    fun saveCurrentScan() {
        val current = _valuationUiState.value as? ValuationUiState.Success ?: return
        if (_isSavingScan.value || _lastSavedScanId.value != null) return
        val result = current.result
        val cond = _conditionState.value
        val (adjMin, adjMax) = computeAdjustedRange(result, cond)

        viewModelScope.launch {
            _isSavingScan.value = true
            try {
                val thumb = withContext(Dispatchers.Default) {
                    encodeBitmapThumbnailBase64(_capturedBitmap.value)
                }
                val doc = GadgetScanDoc(
                    gadgetName = result.name,
                    brand = result.brand,
                    model = result.model,
                    category = result.category,
                    estimatedSpecs = result.estimatedSpecs,
                    confidenceScore = result.confidenceScore,
                    ukUsedMin = result.ukUsedMin,
                    ukUsedMax = result.ukUsedMax,
                    fairlyUsedMin = result.fairlyUsedMin,
                    fairlyUsedMax = result.fairlyUsedMax,
                    marketTrend = result.marketTrend,
                    conditionFactors = result.conditionFactors,
                    commonIssues = result.commonIssues,
                    resaleAdvice = result.resaleAdvice,
                    similarAlternatives = result.similarAlternatives,
                    localMarketAnalysis = result.localMarketAnalysis,
                    screenVerificationTips = result.screenVerificationTips,
                    batteryInspectionTips = result.batteryInspectionTips,
                    lockVerificationTips = result.lockVerificationTips,
                    standardRepairsWarning = result.standardRepairsWarning,
                    physicalCondition = cond.selectedCondition,
                    adjustedMin = adjMin,
                    adjustedMax = adjMax,
                    thumbnailBase64 = thumb
                )
                repository.saveScan(doc)
                    .onSuccess { id ->
                        _lastSavedScanId.value = id
                        emitMessage("Saved to your scan history.")
                    }
                    .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to save scan.") }
            } finally {
                _isSavingScan.value = false
            }
        }
    }

    // --- Watchlist Actions ---
    fun addToWatchlist(
        name: String,
        brand: String,
        category: String,
        ukMin: Long,
        ukMax: Long,
        fairlyMin: Long,
        fairlyMax: Long,
        trend: String
    ) {
        viewModelScope.launch {
            val ukMid = (ukMin + ukMax) / 2L
            val fairlyMid = (fairlyMin + fairlyMax) / 2L
            val point = "${System.currentTimeMillis()}|$ukMid|$fairlyMid"
            communityRepository.addToWatchlist(
                WatchlistItemDoc(
                    gadgetName = name,
                    brand = brand,
                    category = category,
                    latestUkMin = ukMin,
                    latestUkMax = ukMax,
                    latestFairlyMin = fairlyMin,
                    latestFairlyMax = fairlyMax,
                    marketTrend = trend,
                    pricePoints = listOf(point)
                )
            ).onSuccess {
                emitMessage("Added \"$name\" to your price watchlist.")
            }.onFailure { e ->
                emitMessage(e.localizedMessage ?: "Could not add to watchlist.")
            }
        }
    }

    fun refreshWatchlistPrice(item: WatchlistItemDoc) {
        if (_isRefreshingWatchId.value != null) return
        viewModelScope.launch {
            _isRefreshingWatchId.value = item.id
            try {
                val latest = aiService.analyzeGadget(item.gadgetName, item.category, null)
                communityRepository.appendWatchlistPoint(
                    watchId = item.id,
                    ukMin = latest.ukUsedMin,
                    ukMax = latest.ukUsedMax,
                    fairlyMin = latest.fairlyUsedMin,
                    fairlyMax = latest.fairlyUsedMax,
                    trend = latest.marketTrend,
                    existingPoints = item.pricePoints
                ).onSuccess {
                    val mid = (latest.ukUsedMin + latest.ukUsedMax) / 2L
                    val target = item.targetPriceNgn
                    if (target != null && target > 0L && (latest.ukUsedMin <= target || mid <= target)) {
                        _targetHitEvents.tryEmit(item.gadgetName to mid)
                        emitMessage("Target hit for ${item.gadgetName}!")
                    } else {
                        emitMessage("Updated live price for ${item.gadgetName}.")
                    }
                }.onFailure { e ->
                    emitMessage(e.localizedMessage ?: "Could not save price snapshot.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Price refresh failed.")
            } finally {
                _isRefreshingWatchId.value = null
            }
        }
    }

    fun updateWatchlistTargetPrice(watchId: String, targetPriceNgn: Long?) {
        viewModelScope.launch {
            communityRepository.updateWatchlistTargetPrice(watchId, targetPriceNgn)
                .onSuccess {
                    emitMessage(if (targetPriceNgn != null) "Target price alert updated." else "Target price alert cleared.")
                }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not update target price.") }
        }
    }

    fun deleteWatchlistItem(id: String) {
        viewModelScope.launch {
            communityRepository.deleteWatchlistItem(id)
                .onSuccess { emitMessage("Removed from watchlist.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not remove item.") }
        }
    }

    // --- Favorites & Seller Stock Manager ---
    fun toggleFavoriteShop(shop: ShopDoc) {
        if (shop.id.isBlank()) return
        val currentlySaved = shop.id in favoriteShopIds.value
        viewModelScope.launch {
            communityRepository.toggleFavoriteShop(shop, currentlySaved)
                .onSuccess { saved ->
                    emitMessage(if (saved) "Saved ${shop.shopName} to bookmarks." else "Removed ${shop.shopName} from saved.")
                }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not update bookmark.") }
        }
    }

    fun toggleFavoriteDeal(deal: ShopListingDoc) {
        if (deal.id.isBlank()) return
        val currentlySaved = deal.id in favoriteDealIds.value
        viewModelScope.launch {
            communityRepository.toggleFavoriteDeal(deal, currentlySaved)
                .onSuccess { saved ->
                    emitMessage(if (saved) "Saved deal to bookmarks." else "Removed deal from saved.")
                }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not update bookmark.") }
        }
    }

    fun setManagedShopForStock(shopId: String?) {
        _managedShopId.value = shopId
    }

    fun markListingSold(shopId: String, listingId: String) {
        viewModelScope.launch {
            communityRepository.markListingSold(shopId, listingId)
                .onSuccess { emitMessage("Listing marked as sold.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not mark item sold.") }
        }
    }

    fun deleteSellerListing(shopId: String, listingId: String) {
        viewModelScope.launch {
            communityRepository.deleteListing(shopId, listingId)
                .onSuccess { emitMessage("Listing deleted.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not delete listing.") }
        }
    }

    // --- Notifications ---
    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { communityRepository.markNotificationRead(notifId) }
    }

    // --- History Actions ---
    fun openScanDetail(scan: GadgetScanDoc) {
        _selectedScanDetail.value = scan
        navigateTo(AppRoutes.SCAN_DETAIL)
    }

    fun deleteScan(scanId: String) {
        if (scanId.isBlank()) return
        viewModelScope.launch {
            repository.deleteScan(scanId)
                .onSuccess {
                    if (_selectedScanDetail.value?.id == scanId) {
                        _selectedScanDetail.value = null
                        if (_currentRoute.value == AppRoutes.SCAN_DETAIL) popBack()
                    }
                    emitMessage("Scan deleted.")
                }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not delete scan.") }
        }
    }

    fun clearAllScans() {
        val ids = scansHistory.value.map { it.id }.filter { it.isNotBlank() }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.clearAllScans(ids)
                .onSuccess { emitMessage("Scan history cleared.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not clear history.") }
        }
    }

    // --- Compare Actions ---
    fun updateCompareMode(mode: ComparisonMode) { _compareMode.value = mode }
    fun updateCompareDeviceA(value: String) { _compareDeviceA.value = value }
    fun updateCompareDeviceB(value: String) { _compareDeviceB.value = value }

    fun prefillCompare(deviceA: String, deviceB: String? = null) {
        _compareDeviceA.value = deviceA
        if (deviceB != null) _compareDeviceB.value = deviceB
        switchTab(AppRoutes.COMPARE)
    }

    fun runComparison() {
        val a = _compareDeviceA.value.trim()
        val b = _compareDeviceB.value.trim()
        val mode = _compareMode.value
        if (a.isBlank() || b.isBlank()) {
            emitMessage("Enter both gadgets before comparing.")
            return
        }
        viewModelScope.launch {
            _comparisonUiState.value = ComparisonUiState.Loading
            try {
                val res = aiService.compareGadgets(a, b, mode)
                _comparisonUiState.value = ComparisonUiState.Success(res)
                val rowsSerialized = res.rows.map { "${it.label}||${it.gadgetAValue}||${it.gadgetBValue}" }
                repository.saveComparison(
                    ComparisonDoc(
                        gadgetAName = res.gadgetAName,
                        gadgetBName = res.gadgetBName,
                        mode = mode.key,
                        gadgetAUkMin = res.gadgetAUkMin,
                        gadgetAUkMax = res.gadgetAUkMax,
                        gadgetAFairlyMin = res.gadgetAFairlyMin,
                        gadgetAFairlyMax = res.gadgetAFairlyMax,
                        gadgetBUkMin = res.gadgetBUkMin,
                        gadgetBUkMax = res.gadgetBUkMax,
                        gadgetBFairlyMin = res.gadgetBFairlyMin,
                        gadgetBFairlyMax = res.gadgetBFairlyMax,
                        summary = res.summary,
                        verdict = res.verdict,
                        detailRows = rowsSerialized
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Comparison failed. Please check your connection and retry."
                _comparisonUiState.value = ComparisonUiState.Error(msg)
            }
        }
    }

    fun deleteComparison(id: String) {
        if (id.isBlank()) return
        viewModelScope.launch {
            repository.deleteComparison(id)
                .onSuccess { emitMessage("Comparison removed.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to remove comparison.") }
        }
    }

    // --- Shop Directory, Reviews, Reports, Spotlight & Edit Requests ---
    fun selectState(state: String) { _selectedState.value = state }
    fun selectShopCategory(category: String) { _selectedShopCategory.value = category }
    fun setActiveShopForSheet(shopId: String?) { _activeShopId.value = shopId }

    fun submitShopApplication(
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
        verificationDocBase64: String?,
        onSubmitted: () -> Unit
    ) {
        if (_isSubmittingShop.value) return
        viewModelScope.launch {
            _isSubmittingShop.value = true
            try {
                repository.submitShopApplication(
                    shopName, ownerName, phone, whatsapp, email, state, city, address,
                    categories, description, logoBase64, verificationDocName, verificationDocBase64
                ).onSuccess {
                    emitMessage("Application submitted! Status is Pending until admin review.")
                    onSubmitted()
                }.onFailure { e ->
                    emitMessage(e.localizedMessage ?: "Could not submit shop application.")
                }
            } finally {
                _isSubmittingShop.value = false
            }
        }
    }

    fun submitShopReview(shopId: String, rating: Int, comment: String) {
        viewModelScope.launch {
            communityRepository.submitShopReview(shopId, rating, comment)
                .onSuccess { emitMessage("Review posted.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not submit review.") }
        }
    }

    fun deleteShopReview(shopId: String, reviewId: String) {
        viewModelScope.launch {
            communityRepository.deleteShopReview(shopId, reviewId)
                .onSuccess { emitMessage("Review deleted.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not delete review.") }
        }
    }

    fun submitShopReport(shop: ShopDoc, reason: String, details: String?) {
        viewModelScope.launch {
            communityRepository.submitShopReport(shop, reason, details)
                .onSuccess { emitMessage("Report submitted to Admin Portal for review.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not submit report.") }
        }
    }

    fun submitShopListing(shop: ShopDoc, title: String, condition: String, priceNgn: Long, notes: String?) {
        viewModelScope.launch {
            communityRepository.submitShopListing(shop, title, condition, priceNgn, notes)
                .onSuccess { emitMessage("Featured stock item submitted for admin approval.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not post stock item.") }
        }
    }

    fun submitEditRequest(
        shop: ShopDoc,
        phone: String,
        whatsapp: String,
        city: String,
        address: String,
        description: String?,
        categories: List<String>
    ) {
        viewModelScope.launch {
            communityRepository.submitEditRequest(shop, phone, whatsapp, city, address, description, categories)
                .onSuccess { emitMessage("Edit request sent to admin for review.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not submit edit request.") }
        }
    }

    // --- Admin Portal Moderation (audited + seller notified) ---
    fun loadShopVerification(shopId: String) {
        if (shopId.isBlank()) return
        viewModelScope.launch {
            repository.fetchShopVerification(shopId)
                .onSuccess { doc -> _shopVerificationCache.value = _shopVerificationCache.value + (shopId to doc) }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not load verification details.") }
        }
    }

    fun approveShop(shop: ShopDoc) {
        viewModelScope.launch {
            communityRepository.moderateShopWithReason(shop, "approved", verified = true, reason = "Verified by Gadget Valuer NG Admin.")
                .onSuccess { emitMessage("Shop approved, verified & seller notified.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to approve shop.") }
        }
    }

    fun rejectShopWithReason(shop: ShopDoc, reason: String) {
        viewModelScope.launch {
            communityRepository.moderateShopWithReason(shop, "rejected", verified = false, reason = reason)
                .onSuccess { emitMessage("Shop rejected & seller notified.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to reject shop.") }
        }
    }

    fun suspendShopWithReason(shop: ShopDoc, reason: String) {
        viewModelScope.launch {
            communityRepository.moderateShopWithReason(shop, "suspended", verified = false, reason = reason)
                .onSuccess { emitMessage("Shop suspended & seller notified.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to suspend shop.") }
        }
    }

    fun updateShopOperatingState(shop: ShopDoc, newState: String) {
        viewModelScope.launch {
            repository.updateShopState(shop.id, newState)
                .onSuccess {
                    communityRepository.writeAuditLog("Changed State", "shop", shop.id, shop.shopName, "Moved to $newState")
                    emitMessage("Shop moved to $newState.")
                }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to update shop state.") }
        }
    }

    fun deleteShop(shop: ShopDoc) {
        viewModelScope.launch {
            repository.deleteShop(shop.id)
                .onSuccess {
                    communityRepository.writeAuditLog("Deleted Shop", "shop", shop.id, shop.shopName)
                    emitMessage("Shop listing deleted.")
                }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to delete shop.") }
        }
    }

    fun updateReportStatus(report: ShopReportDoc, status: String) {
        viewModelScope.launch {
            communityRepository.updateReportStatus(report, status)
                .onSuccess { emitMessage("Report marked $status.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not update report.") }
        }
    }

    fun moderateListing(listing: ShopListingDoc, status: String) {
        viewModelScope.launch {
            communityRepository.moderateListing(listing, status)
                .onSuccess { emitMessage("Featured item $status.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not update featured item.") }
        }
    }

    fun reviewEditRequest(req: ShopEditRequestDoc, approve: Boolean) {
        viewModelScope.launch {
            communityRepository.reviewEditRequest(req, approve)
                .onSuccess { emitMessage(if (approve) "Edits applied to live shop." else "Edit request rejected.") }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Could not review edit request.") }
        }
    }

    fun seedStarterShops() {
        viewModelScope.launch {
            repository.seedStarterShopsAsAdmin()
                .onSuccess { count ->
                    communityRepository.writeAuditLog("Seeded Starters", "system", "starter_shops", "$count shops")
                    emitMessage("Added $count starter verified shops.")
                }
                .onFailure { e -> emitMessage(e.localizedMessage ?: "Failed to seed starter shops.") }
        }
    }
}

class MainViewModelFactory(
    private val repository: GadgetRepository,
    private val communityRepository: GadgetCommunityRepository,
    private val aiService: GadgetAiService,
    private val currentUserId: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository, communityRepository, aiService, currentUserId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
