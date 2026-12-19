package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NigerianStates
import com.example.data.ShopDoc
import com.example.ui.AppRoutes
import com.example.ui.MainViewModel
import com.example.ui.components.VerifiedShopBadge
import com.example.ui.components.dialPhone
import com.example.ui.components.formatNaira
import com.example.ui.components.formatTimestampDate
import com.example.ui.components.openWhatsApp
import com.example.ui.components.rememberDecodedBitmap
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.WhatsAppGreen
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.LocalShipping
import com.example.data.ShopListingDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private val REPORT_REASONS = listOf(
    "Suspected scam",
    "Wrong location / closed",
    "Misleading pricing",
    "Fake / cloned gadgets",
    "Other"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShopsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val selectedState by viewModel.selectedState.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedShopCategory.collectAsStateWithLifecycle()
    val shops by viewModel.approvedShopsByState.collectAsStateWithLifecycle()
    val allApprovedShops by viewModel.allApprovedShops.collectAsStateWithLifecycle()
    val allDeals by viewModel.allApprovedDeals.collectAsStateWithLifecycle()
    val reviewStats by viewModel.shopReviewStats.collectAsStateWithLifecycle()
    val favoriteShops by viewModel.favoriteShops.collectAsStateWithLifecycle()
    val favoriteShopIds by viewModel.favoriteShopIds.collectAsStateWithLifecycle()
    val favoriteDeals by viewModel.favoriteDeals.collectAsStateWithLifecycle()
    val favoriteDealIds by viewModel.favoriteDealIds.collectAsStateWithLifecycle()
    val activeReviews by viewModel.activeShopReviews.collectAsStateWithLifecycle()
    val activeListings by viewModel.activeShopListings.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val currentUid = Firebase.auth.currentUser?.uid.orEmpty()

    var activeSection by remember { mutableStateOf("directory") } // "directory", "deals", "saved"
    var directorySearch by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf("Top Rated") } // "Top Rated", "Most Reviewed", "Name"
    var deliveryOnly by remember { mutableStateOf(false) }

    var showStateSheet by remember { mutableStateOf(false) }
    var stateSearch by remember { mutableStateOf("") }
    var selectedShopDetail by remember { mutableStateOf<ShopDoc?>(null) }
    var reportTarget by remember { mutableStateOf<ShopDoc?>(null) }

    val approvedShopsMap = remember(allApprovedShops) {
        allApprovedShops.associateBy { it.id }
    }

    val filteredShops = remember(shops, selectedCategory, directorySearch, sortMode, deliveryOnly, reviewStats) {
        val q = directorySearch.trim()
        val base = shops.filter { shop ->
            val catOk = selectedCategory == "All" || shop.categories.any { it.equals(selectedCategory, ignoreCase = true) }
            val delOk = !deliveryOnly || shop.deliveryAvailable
            val qOk = q.isBlank() ||
                shop.shopName.contains(q, ignoreCase = true) ||
                shop.city.contains(q, ignoreCase = true) ||
                shop.address.contains(q, ignoreCase = true)
            catOk && delOk && qOk
        }
        when (sortMode) {
            "Most Reviewed" -> base.sortedWith(
                compareByDescending<ShopDoc> { reviewStats[it.id]?.second ?: 0 }
                    .thenByDescending { reviewStats[it.id]?.first ?: 0.0 }
                    .thenBy { it.shopName.lowercase() }
            )
            "Name" -> base.sortedBy { it.shopName.lowercase() }
            else -> base.sortedWith(
                compareByDescending<ShopDoc> { reviewStats[it.id]?.first ?: 0.0 }
                    .thenByDescending { reviewStats[it.id]?.second ?: 0 }
                    .thenBy { it.shopName.lowercase() }
            )
        }
    }

    val filteredDeals = remember(allDeals, directorySearch) {
        val q = directorySearch.trim()
        if (q.isBlank()) allDeals
        else allDeals.filter { d ->
            d.title.contains(q, ignoreCase = true) || d.shopName.contains(q, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Registered Shops",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Approved gadget dealers by Nigerian state",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { viewModel.navigateTo(AppRoutes.SHOP_REGISTER) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("register_shop_button")
                    ) {
                        Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply")
                    }
                }
            }

            // Segmented Toggle: Directory | Deals | Saved
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "directory" to "Directory",
                        "deals" to "Deals (${allDeals.size})",
                        "saved" to "Saved (${favoriteShops.size + favoriteDeals.size})"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = activeSection == key,
                            onClick = { activeSection = key },
                            label = { Text(label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("shops_tab_$key")
                        )
                    }
                }
            }

            if (activeSection == "directory") {
                // State Picker Button (All 36 states + FCT)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStateSheet = true }
                            .testTag("state_picker_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = "Selected state",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Operating State",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = selectedState,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Choose state",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Live Keyword Search
                item {
                    OutlinedTextField(
                        value = directorySearch,
                        onValueChange = { directorySearch = it },
                        placeholder = { Text("Search shop name, area or address...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shops_search_input")
                    )
                }

                // Quick state chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NigerianStates.POPULAR_QUICK_CHIPS.forEach { stateName ->
                            FilterChip(
                                selected = selectedState == stateName,
                                onClick = { viewModel.selectState(stateName) },
                                label = { Text(stateName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }

                // Sort & Delivery Available chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = deliveryOnly,
                            onClick = { deliveryOnly = !deliveryOnly },
                            leadingIcon = { Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Delivery Available") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("filter_delivery_available")
                        )
                        listOf("Top Rated", "Most Reviewed", "Name").forEach { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                                label = { Text("Sort: $mode") },
                                modifier = Modifier.testTag("sort_${mode.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }

                // Category filter chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (listOf("All") + NigerianStates.SHOP_CATEGORIES).forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { viewModel.selectShopCategory(cat) },
                                label = { Text(cat) }
                            )
                        }
                    }
                }

                if (filteredShops.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = if (deliveryOnly || directorySearch.isNotBlank() || selectedCategory != "All") {
                                        "No shops match your current filters in $selectedState."
                                    } else {
                                        "No registered shops available in this state yet. Registered sellers can apply to be listed."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = { viewModel.navigateTo(AppRoutes.SHOP_REGISTER) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("empty_state_apply_shop_button")
                                ) {
                                    Text("Apply to List Your Shop")
                                }
                            }
                        }
                    }
                } else {
                    items(filteredShops, key = { it.id }) { shop ->
                        val stats = reviewStats[shop.id]
                        ApprovedShopCard(
                            shop = shop,
                            avgRating = stats?.first,
                            reviewCount = stats?.second ?: 0,
                            isSaved = shop.id in favoriteShopIds,
                            onToggleSave = { viewModel.toggleFavoriteShop(shop) },
                            onCall = { dialPhone(context, shop.phone) },
                            onWhatsApp = {
                                openWhatsApp(
                                    context,
                                    shop.whatsapp.ifBlank { shop.phone },
                                    "Hello ${shop.shopName}, I found your shop on Gadget Valuer NG."
                                )
                            },
                            onView = { selectedShopDetail = shop }
                        )
                    }
                }
            } else if (activeSection == "deals") {
                item {
                    OutlinedTextField(
                        value = directorySearch,
                        onValueChange = { directorySearch = it },
                        placeholder = { Text("Search deals or shop name...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (filteredDeals.isEmpty()) {
                    item {
                        EmptyAdminLikeShopCard(
                            icon = Icons.Default.LocalOffer,
                            text = "No approved featured deals live yet. Verified shops can submit stock items from Account."
                        )
                    }
                } else {
                    items(filteredDeals, key = { "${it.shopId}_${it.id}" }) { deal ->
                        DealFeedCard(
                            deal = deal,
                            isSaved = deal.id in favoriteDealIds,
                            onToggleSave = { viewModel.toggleFavoriteDeal(deal) },
                            onOpenShop = {
                                approvedShopsMap[deal.shopId]?.let { selectedShopDetail = it }
                                    ?: viewModel.emitMessage("Shop profile is loading or unavailable.")
                            }
                        )
                    }
                }
            } else {
                // Saved Bookmarks Section
                if (favoriteShops.isEmpty() && favoriteDeals.isEmpty()) {
                    item {
                        EmptyAdminLikeShopCard(
                            icon = Icons.Default.BookmarkBorder,
                            text = "Tap the bookmark icon on any shop or deal to save it here for quick access."
                        )
                    }
                } else {
                    if (favoriteShops.isNotEmpty()) {
                        item {
                            Text("Saved Shops (${favoriteShops.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(favoriteShops, key = { "fav_shop_${it.shopId}" }) { fav ->
                            val liveShop = approvedShopsMap[fav.shopId]
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        liveShop?.let { selectedShopDetail = it }
                                            ?: viewModel.emitMessage("Shop is currently unavailable.")
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(fav.shopName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${fav.city}, ${fav.state}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.toggleFavoriteShop(
                                                liveShop ?: ShopDoc(id = fav.shopId, shopName = fav.shopName, state = fav.state, city = fav.city)
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.Bookmark, contentDescription = "Remove bookmark", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                    if (favoriteDeals.isNotEmpty()) {
                        item {
                            Text("Saved Deals (${favoriteDeals.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(favoriteDeals, key = { "fav_deal_${it.listingId}" }) { fav ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        approvedShopsMap[fav.shopId]?.let { selectedShopDetail = it }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(fav.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${fav.shopName} • ${fav.condition}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = formatNaira(fav.priceNgn),
                                            fontFamily = JetBrainsMonoFont,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.toggleFavoriteDeal(
                                                ShopListingDoc(
                                                    id = fav.listingId,
                                                    shopId = fav.shopId,
                                                    shopName = fav.shopName,
                                                    title = fav.title,
                                                    condition = fav.condition,
                                                    priceNgn = fav.priceNgn
                                                )
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.Bookmark, contentDescription = "Remove saved deal", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    // Searchable Full 36 States + FCT Picker Sheet
    if (showStateSheet) {
        ModalBottomSheet(onDismissRequest = { showStateSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Select Nigerian State (36 + FCT)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = stateSearch,
                    onValueChange = { stateSearch = it },
                    placeholder = { Text("Search state...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                val matching = remember(stateSearch) {
                    if (stateSearch.isBlank()) NigerianStates.ALL
                    else NigerianStates.ALL.filter { it.contains(stateSearch, ignoreCase = true) }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(matching) { st ->
                        val isSelected = st == selectedState
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectState(st)
                                    showStateSheet = false
                                    stateSearch = ""
                                }
                        ) {
                            Text(
                                text = st,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Shop Detail Sheet with Spotlight Stock Items, Reviews & Buyer Reporting
    val shopToShow = selectedShopDetail
    if (shopToShow != null) {
        LaunchedEffect(shopToShow.id) {
            viewModel.setActiveShopForSheet(shopToShow.id)
        }
        DisposableEffect(shopToShow.id) {
            onDispose { viewModel.setActiveShopForSheet(null) }
        }

        val myExistingReview = remember(activeReviews, currentUid) {
            activeReviews.firstOrNull { it.authorUid == currentUid || it.id == currentUid }
        }
        var reviewRating by remember(shopToShow.id, myExistingReview?.id) {
            mutableIntStateOf(myExistingReview?.rating ?: 5)
        }
        var reviewComment by remember(shopToShow.id, myExistingReview?.id) {
            mutableStateOf(myExistingReview?.comment.orEmpty())
        }
        val logoBitmap = rememberDecodedBitmap(shopToShow.logoBase64)
        val avgRating = remember(activeReviews) {
            if (activeReviews.isEmpty()) null
            else activeReviews.map { it.rating }.average()
        }

        ModalBottomSheet(onDismissRequest = { selectedShopDetail = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap.asImageBitmap(),
                                contentDescription = shopToShow.shopName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                Icons.Default.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = shopToShow.shopName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VerifiedShopBadge(verified = shopToShow.verified)
                            if (avgRating != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = String.format("%.1f (%d)", avgRating, activeReviews.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    val detailSaved = shopToShow.id in favoriteShopIds
                    IconButton(
                        onClick = { viewModel.toggleFavoriteShop(shopToShow) },
                        modifier = Modifier.testTag("detail_bookmark_shop_${shopToShow.id}")
                    ) {
                        Icon(
                            imageVector = if (detailSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (detailSaved) "Remove bookmark" else "Save shop",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = "${shopToShow.city}, ${shopToShow.state}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Address: ${shopToShow.address}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Owner: ${shopToShow.ownerName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!shopToShow.description.isNullOrBlank()) {
                    Text(
                        text = shopToShow.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (shopToShow.categories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        shopToShow.categories.forEach { cat ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { dialPhone(context, shopToShow.phone) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Call")
                    }
                    Button(
                        onClick = {
                            openWhatsApp(
                                context,
                                shopToShow.whatsapp.ifBlank { shopToShow.phone },
                                "Hello ${shopToShow.shopName}, I found your shop on Gadget Valuer NG."
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                }

                // Approved Featured Stock Items
                HorizontalDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Featured Stock Items", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (activeListings.isEmpty()) {
                    Text(
                        text = "No featured stock items posted yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    activeListings.forEach { listing ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(listing.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(999.dp)) {
                                        Text(
                                            text = listing.condition,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = formatNaira(listing.priceNgn),
                                    fontFamily = JetBrainsMonoFont,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (!listing.notes.isNullOrBlank()) {
                                    Text(listing.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                // Ratings & Reviews
                HorizontalDivider()
                Text("Ratings & Reviews", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (myExistingReview == null) "Leave a review for this shop" else "Update your review",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { reviewRating = star },
                                    modifier = Modifier.testTag("review_star_$star")
                                ) {
                                    Icon(
                                        imageVector = if (star <= reviewRating) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Rate $star stars",
                                        tint = StatusAmber
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = reviewComment,
                            onValueChange = { if (it.length <= 400) reviewComment = it },
                            placeholder = { Text("Share pricing accuracy, service & gadget condition...") },
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("review_comment_input")
                        )
                        Button(
                            onClick = {
                                if (reviewComment.isBlank()) {
                                    viewModel.emitMessage("Please write a short comment before posting.")
                                } else {
                                    viewModel.submitShopReview(shopToShow.id, reviewRating, reviewComment.trim())
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_review_button")
                        ) {
                            Text(if (myExistingReview == null) "Post Review" else "Update Review")
                        }
                    }
                }

                if (activeReviews.isEmpty()) {
                    Text(
                        text = "No reviews yet. Be the first buyer or visitor to rate this shop.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    activeReviews.forEach { review ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(review.authorName.ifBlank { "Verified User" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            repeat(review.rating.coerceIn(1, 5)) {
                                                Icon(Icons.Default.Star, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(14.dp))
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = formatTimestampDate(review.updatedAt?.toDate()?.time ?: review.createdAt?.toDate()?.time),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (review.authorUid == currentUid || review.id == currentUid || isAdmin) {
                                        IconButton(
                                            onClick = { viewModel.deleteShopReview(shopToShow.id, review.id) },
                                            modifier = Modifier.testTag("delete_review_${review.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete review",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                                Text(review.comment, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Report Listing Button
                HorizontalDivider()
                OutlinedButton(
                    onClick = { reportTarget = shopToShow },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("report_shop_button")
                ) {
                    Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report Listing", color = MaterialTheme.colorScheme.error)
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Report Listing Dialog
    val reporting = reportTarget
    if (reporting != null) {
        var selectedReason by remember { mutableStateOf(REPORT_REASONS.first()) }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("Report ${reporting.shopName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Select the issue so our admin can investigate promptly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        REPORT_REASONS.forEach { reason ->
                            FilterChip(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason },
                                label = { Text(reason) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { if (it.length <= 500) details = it },
                        label = { Text("Additional details (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitShopReport(reporting, selectedReason, details.trim().takeIf { it.isNotEmpty() })
                        reportTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyAdminLikeShopCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DealFeedCard(
    deal: ShopListingDoc,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onOpenShop: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenShop() }
            .testTag("deal_card_${deal.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(deal.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(deal.shopName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("bookmark_deal_${deal.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove saved deal" else "Save deal",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatNaira(deal.priceNgn),
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = deal.condition,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            if (!deal.notes.isNullOrBlank()) {
                Text(deal.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApprovedShopCard(
    shop: ShopDoc,
    avgRating: Double?,
    reviewCount: Int,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onView: () -> Unit
) {
    val logoBitmap = rememberDecodedBitmap(shop.logoBase64)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_card_${shop.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    if (logoBitmap != null) {
                        Image(
                            bitmap = logoBitmap.asImageBitmap(),
                            contentDescription = shop.shopName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = shop.shopName,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = shop.shopName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${shop.city} • ${shop.state}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VerifiedShopBadge(verified = shop.verified)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = if (reviewCount > 0 && avgRating != null) String.format("%.1f (%d)", avgRating, reviewCount) else "No reviews",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("bookmark_shop_${shop.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove bookmark" else "Save shop",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (shop.deliveryAvailable) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Delivery available",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (shop.categories.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    shop.categories.forEach { cat ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCall,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call", maxLines = 1)
                }
                Button(
                    onClick = onWhatsApp,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onView,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("View Shop", maxLines = 1)
                }
            }
        }
    }
}
