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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GadgetRepository
import com.example.data.NigerianStates
import com.example.data.ShopDoc
import com.example.data.ShopVerificationDoc
import com.example.ui.MainViewModel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedShopBadge
import com.example.ui.components.rememberDecodedBitmap
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.TrendFalling
import com.example.ui.theme.TrendRising
import com.example.ui.theme.TrendStable
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private data class ReasonActionTarget(val shop: ShopDoc, val action: String) // "reject" or "suspend"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPortalScreen(viewModel: MainViewModel) {
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val allShops by viewModel.allShopsForAdmin.collectAsStateWithLifecycle()
    val allReports by viewModel.allReportsForAdmin.collectAsStateWithLifecycle()
    val allListings by viewModel.allListingsForAdmin.collectAsStateWithLifecycle()
    val allEdits by viewModel.allEditRequestsForAdmin.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogsForAdmin.collectAsStateWithLifecycle()
    val verificationCache by viewModel.shopVerificationCache.collectAsStateWithLifecycle()

    val currentEmail = Firebase.auth.currentUser?.email.orEmpty()
    val strictlyAuthorized = isAdmin &&
        Firebase.auth.currentUser?.isEmailVerified == true &&
        GadgetRepository.isAdminEmail(currentEmail)

    // Hard client-side access guard (mirrors strict Firestore rules)
    if (!strictlyAuthorized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier.widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Access restricted",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "Admin Access Restricted",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "The Gadget Valuer NG Admin Portal is strictly linked to the authorized administrator Google account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { viewModel.popBack() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Return to App")
                    }
                }
            }
        }
        return
    }

    var portalTab by remember { mutableStateOf("Shops") }
    var filterStatus by remember { mutableStateOf("Pending") }
    var filterState by remember { mutableStateOf("All States") }
    var searchQuery by remember { mutableStateOf("") }
    var showStateFilterDialog by remember { mutableStateOf(false) }
    var stateEditTarget by remember { mutableStateOf<ShopDoc?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<ShopDoc?>(null) }
    var reasonTarget by remember { mutableStateOf<ReasonActionTarget?>(null) }

    val pendingCount = remember(allShops) { allShops.count { it.status.equals("pending", true) } }
    val approvedCount = remember(allShops) { allShops.count { it.status.equals("approved", true) } }
    val rejectedCount = remember(allShops) { allShops.count { it.status.equals("rejected", true) } }
    val suspendedCount = remember(allShops) { allShops.count { it.status.equals("suspended", true) } }
    val openReportsCount = remember(allReports) { allReports.count { it.status.equals("open", true) } }
    val pendingListingsCount = remember(allListings) { allListings.count { it.status.equals("pending", true) } }
    val pendingEditsCount = remember(allEdits) { allEdits.count { it.status.equals("pending", true) } }
    val coveredStatesCount = remember(allShops) {
        allShops.filter { it.status.equals("approved", true) }.map { it.state }.distinct().size
    }

    val filteredShops = remember(allShops, filterStatus, filterState, searchQuery) {
        allShops.filter { shop ->
            val matchesStatus = when (filterStatus) {
                "Pending" -> shop.status.equals("pending", true)
                "Approved" -> shop.status.equals("approved", true)
                "Rejected" -> shop.status.equals("rejected", true)
                "Suspended" -> shop.status.equals("suspended", true)
                else -> true
            }
            val matchesState = filterState == "All States" || shop.state.equals(filterState, true)
            val q = searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                shop.shopName.contains(q, true) ||
                shop.ownerName.contains(q, true) ||
                shop.city.contains(q, true) ||
                shop.state.contains(q, true) ||
                shop.phone.contains(q, true)
            matchesStatus && matchesState && matchesQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Dedicated Portal Header Banner
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(colors = listOf(BrandPurpleDeep, BrandPurple))
                        )
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.popBack() },
                            modifier = Modifier.testTag("admin_portal_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit Admin Portal",
                                tint = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Admin Portal",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = currentEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        if (allShops.isEmpty()) {
                            TextButton(
                                onClick = { viewModel.seedStarterShops() },
                                modifier = Modifier.testTag("seed_starter_shops_button")
                            ) {
                                Text("Seed", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Horizontal KPI Overview Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PortalKpiTile("Pending Shops", pendingCount.toString())
                        PortalKpiTile("Open Reports", openReportsCount.toString())
                        PortalKpiTile("Spotlight", pendingListingsCount.toString())
                        PortalKpiTile("Edits", pendingEditsCount.toString())
                        PortalKpiTile("Approved", approvedCount.toString())
                        PortalKpiTile("States Live", "$coveredStatesCount/37")
                    }
                }
            }

            // 6 Section Tabs (including Insights analytics)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Insights" to 0,
                        "Shops" to pendingCount,
                        "Reports" to openReportsCount,
                        "Spotlight" to pendingListingsCount,
                        "Edits" to pendingEditsCount,
                        "Audit Log" to auditLogs.size
                    ).forEach { (tab, badge) ->
                        FilterChip(
                            selected = portalTab == tab,
                            onClick = { portalTab = tab },
                            label = { Text(if (badge > 0 && tab != "Audit Log") "$tab ($badge)" else tab) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("admin_tab_${tab.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }

            when (portalTab) {
                "Insights" -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            AdminInsightsOverview(
                                pendingCount = pendingCount,
                                approvedCount = approvedCount,
                                rejectedCount = rejectedCount,
                                suspendedCount = suspendedCount,
                                openReportsCount = openReportsCount,
                                pendingListingsCount = pendingListingsCount,
                                pendingEditsCount = pendingEditsCount,
                                allShops = allShops,
                                onJumpToTab = { target -> portalTab = target }
                            )
                        }
                    }
                }

                "Shops" -> {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search shop, owner, phone, city or state") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_search_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionHeader(
                                    title = "Shop Directory Moderation",
                                    subtitle = "${filteredShops.size} matching listing(s)"
                                )
                                OutlinedButton(
                                    onClick = { showStateFilterDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_state_filter_button")
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (filterState == "All States") "State" else filterState, maxLines = 1)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "Pending" to pendingCount,
                                    "Approved" to approvedCount,
                                    "Rejected" to rejectedCount,
                                    "Suspended" to suspendedCount,
                                    "All" to allShops.size
                                ).forEach { (label, count) ->
                                    FilterChip(
                                        selected = filterStatus == label,
                                        onClick = { filterStatus = label },
                                        label = { Text("$label ($count)") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (filteredShops.isEmpty()) {
                        item { EmptyAdminCard("No shops match the current filter.") }
                    } else {
                        items(filteredShops, key = { it.id }) { shop ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                PortalShopReviewCard(
                                    shop = shop,
                                    verification = verificationCache[shop.id],
                                    onLoadVerification = { viewModel.loadShopVerification(shop.id) },
                                    onApprove = { viewModel.approveShop(shop) },
                                    onReject = { reasonTarget = ReasonActionTarget(shop, "reject") },
                                    onSuspend = { reasonTarget = ReasonActionTarget(shop, "suspend") },
                                    onEditState = { stateEditTarget = shop },
                                    onDelete = { deleteConfirmTarget = shop }
                                )
                            }
                        }
                    }
                }

                "Reports" -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SectionHeader("Buyer Listing Reports", "${allReports.size} total report(s)")
                        }
                    }
                    if (allReports.isEmpty()) {
                        item { EmptyAdminCard("No buyer reports filed yet.") }
                    } else {
                        items(allReports, key = { it.id }) { report ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                AdminReportCard(
                                    report = report,
                                    onResolve = { viewModel.updateReportStatus(report, "resolved") },
                                    onDismiss = { viewModel.updateReportStatus(report, "dismissed") }
                                )
                            }
                        }
                    }
                }

                "Spotlight" -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SectionHeader("Featured Stock Submissions", "${allListings.size} total item(s)")
                        }
                    }
                    if (allListings.isEmpty()) {
                        item { EmptyAdminCard("No featured stock items submitted yet.") }
                    } else {
                        items(allListings, key = { "${it.shopId}_${it.id}" }) { listing ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                AdminListingModerationCard(
                                    listing = listing,
                                    onApprove = { viewModel.moderateListing(listing, "approved") },
                                    onReject = { viewModel.moderateListing(listing, "rejected") }
                                )
                            }
                        }
                    }
                }

                "Edits" -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SectionHeader("Storefront Edit Requests", "${allEdits.size} total request(s)")
                        }
                    }
                    if (allEdits.isEmpty()) {
                        item { EmptyAdminCard("No storefront edit requests pending.") }
                    } else {
                        items(allEdits, key = { "${it.shopId}_${it.id}" }) { req ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                AdminEditRequestCard(
                                    req = req,
                                    onApprove = { viewModel.reviewEditRequest(req, approve = true) },
                                    onReject = { viewModel.reviewEditRequest(req, approve = false) }
                                )
                            }
                        }
                    }
                }

                "Audit Log" -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SectionHeader("Immutable Admin Audit Log", "${auditLogs.size} recorded action(s)")
                        }
                    }
                    if (auditLogs.isEmpty()) {
                        item { EmptyAdminCard("Moderation actions will appear here automatically.") }
                    } else {
                        items(auditLogs, key = { it.id }) { log ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                AdminAuditLogCard(log = log)
                            }
                        }
                    }
                }
            }
        }
    }

    // Reject / Suspend Reason Dialog
    val rTarget = reasonTarget
    if (rTarget != null) {
        var note by remember { mutableStateOf("") }
        val isSuspend = rTarget.action == "suspend"
        AlertDialog(
            onDismissRequest = { reasonTarget = null },
            title = { Text(if (isSuspend) "Suspend ${rTarget.shop.shopName}?" else "Reject ${rTarget.shop.shopName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This note is saved to the audit log and sent straight to the seller.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 450) note = it },
                        label = { Text("Reason / note (recommended)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = note.trim().ifBlank {
                            if (isSuspend) "Suspended by admin review." else "Application did not meet listing requirements."
                        }
                        if (isSuspend) viewModel.suspendShopWithReason(rTarget.shop, cleaned)
                        else viewModel.rejectShopWithReason(rTarget.shop, cleaned)
                        reasonTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSuspend) StatusAmber else MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (isSuspend) "Confirm Suspend" else "Confirm Reject")
                }
            },
            dismissButton = {
                TextButton(onClick = { reasonTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Filter by state dialog
    if (showStateFilterDialog) {
        AlertDialog(
            onDismissRequest = { showStateFilterDialog = false },
            title = { Text("Filter by State") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(listOf("All States") + NigerianStates.ALL) { st ->
                        val selected = st == filterState
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    filterState = st
                                    showStateFilterDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = st,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStateFilterDialog = false }) { Text("Close") }
            }
        )
    }

    // Edit Operating State Dialog
    val editing = stateEditTarget
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { stateEditTarget = null },
            title = { Text("Change Operating State") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(NigerianStates.ALL) { st ->
                        val selected = st == editing.state
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateShopOperatingState(editing, st)
                                    stateEditTarget = null
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = st,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { stateEditTarget = null }) { Text("Close") }
            }
        )
    }

    // Confirm delete dialog
    val toDelete = deleteConfirmTarget
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete shop listing?") },
            text = { Text("Permanently remove \"${toDelete.shopName}\" and its private verification record?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteShop(toDelete)
                        deleteConfirmTarget = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyAdminCard(message: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier.size(32.dp)
            )
            Text(text = message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PortalKpiTile(label: String, value: String) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFont,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortalShopReviewCard(
    shop: ShopDoc,
    verification: ShopVerificationDoc?,
    onLoadVerification: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onSuspend: () -> Unit,
    onEditState: () -> Unit,
    onDelete: () -> Unit
) {
    val logo = rememberDecodedBitmap(shop.logoBase64)
    val docPreview = rememberDecodedBitmap(
        verification?.verificationDocBase64?.takeIf {
            val lower = verification.verificationDocName.orEmpty().lowercase()
            !lower.endsWith(".pdf")
        }
    )

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    if (logo != null) {
                        Image(
                            bitmap = logo.asImageBitmap(),
                            contentDescription = shop.shopName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(shop.shopName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${shop.city}, ${shop.state}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                StatusPill(shop.status)
            }

            if (shop.verified) {
                VerifiedShopBadge(verified = true)
            }

            Text("Owner: ${shop.ownerName}", style = MaterialTheme.typography.bodySmall)
            Text("Phone: ${shop.phone}  •  WhatsApp: ${shop.whatsapp}", style = MaterialTheme.typography.bodySmall)
            Text("Address: ${shop.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (!shop.adminNote.isNullOrBlank()) {
                Text(
                    text = "Note: ${shop.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusAmber,
                    fontWeight = FontWeight.Medium
                )
            }

            if (shop.categories.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    shop.categories.forEach { cat ->
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(999.dp)) {
                            Text(cat, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            if (shop.hasVerificationDoc || verification != null) {
                if (verification == null) {
                    OutlinedButton(
                        onClick = onLoadVerification,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load Private Verification Info")
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!verification.email.isNullOrBlank()) {
                                Text("Seller Email: ${verification.email}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (!verification.verificationDocName.isNullOrBlank()) {
                                Text(
                                    text = "Document: ${verification.verificationDocName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (docPreview != null) {
                                Image(
                                    bitmap = docPreview.asImageBitmap(),
                                    contentDescription = "Submitted verification document",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (shop.status != "approved") {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = TrendRising, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Approve")
                    }
                }
                if (shop.status != "rejected") {
                    OutlinedButton(
                        onClick = onReject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reject")
                    }
                }
                if (shop.status == "approved") {
                    OutlinedButton(
                        onClick = onSuspend,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Suspend")
                    }
                }
                OutlinedButton(
                    onClick = onEditState,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit State")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete shop",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminInsightsOverview(
    pendingCount: Int,
    approvedCount: Int,
    rejectedCount: Int,
    suspendedCount: Int,
    openReportsCount: Int,
    pendingListingsCount: Int,
    pendingEditsCount: Int,
    allShops: List<ShopDoc>,
    onJumpToTab: (String) -> Unit
) {
    val totalShops = allShops.size.coerceAtLeast(1)
    val topStates = remember(allShops) {
        allShops.groupingBy { it.state }.eachCount().entries
            .sortedByDescending { it.value }
            .take(5)
    }
    val topCategories = remember(allShops) {
        allShops.flatMap { it.categories }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }
            .take(5)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeader(
            title = "Marketplace Insights",
            subtitle = "Live directory breakdown & moderation queues"
        )

        // Pending Moderation Queue Quick-Jump Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QueueJumpCard("Pending Shops", pendingCount, Modifier.weight(1f)) { onJumpToTab("Shops") }
            QueueJumpCard("Open Reports", openReportsCount, Modifier.weight(1f)) { onJumpToTab("Reports") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QueueJumpCard("Spotlight", pendingListingsCount, Modifier.weight(1f)) { onJumpToTab("Spotlight") }
            QueueJumpCard("Edit Requests", pendingEditsCount, Modifier.weight(1f)) { onJumpToTab("Edits") }
        }

        // Status Distribution Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Shop Status Distribution (${allShops.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                InsightBarRow("Approved", approvedCount, totalShops, TrendRising)
                InsightBarRow("Pending", pendingCount, totalShops, TrendStable)
                InsightBarRow("Rejected", rejectedCount, totalShops, TrendFalling)
                InsightBarRow("Suspended", suspendedCount, totalShops, StatusAmber)
            }
        }

        // Top States Card
        if (topStates.isNotEmpty()) {
            val maxStateCount = topStates.maxOf { it.value }.coerceAtLeast(1)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Top Nigerian States", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    topStates.forEach { (state, count) ->
                        InsightBarRow(state, count, maxStateCount, MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Most-Listed Categories Card
        if (topCategories.isNotEmpty()) {
            val maxCatCount = topCategories.maxOf { it.value }.coerceAtLeast(1)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Most-Listed Categories", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    topCategories.forEach { (cat, count) ->
                        InsightBarRow(cat, count, maxCatCount, BrandPurple)
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueJumpCard(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (count > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            if (count > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clickable { onClick() }
            .testTag("queue_jump_${label.lowercase().replace(" ", "_")}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = count.toString(),
                fontFamily = JetBrainsMonoFont,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InsightBarRow(
    label: String,
    value: Int,
    max: Int,
    barColor: Color
) {
    val fraction = (value.toFloat() / max.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(value.toString(), fontFamily = JetBrainsMonoFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = if (value > 0) fraction.coerceAtLeast(0.04f) else 0f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
        }
    }
}
