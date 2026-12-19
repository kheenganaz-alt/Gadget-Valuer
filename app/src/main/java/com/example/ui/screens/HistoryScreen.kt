package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.GadgetScanDoc
import com.example.data.WatchlistItemDoc
import com.example.ui.AppRoutes
import com.example.ui.MainViewModel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.components.ConfidenceBadge
import com.example.ui.components.ExpandedDiagnosticsCard
import com.example.ui.components.MarketTrendBadge
import com.example.ui.components.PriceCard
import com.example.ui.components.PriceTrendLineChart
import com.example.ui.components.csvEscape
import com.example.ui.components.exportCsvReport
import com.example.ui.components.exportValuationCardImage
import com.example.ui.components.formatNaira
import com.example.ui.components.formatNairaRange
import com.example.ui.components.formatTimestampDate
import com.example.ui.components.rememberDecodedBitmap
import com.example.ui.components.shareText
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.TrendRising
import com.example.ui.theme.TrendRisingSoft
import com.example.ui.theme.WhatsAppGreen

@Composable
fun HistoryScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scans by viewModel.scansHistory.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val refreshingWatchId by viewModel.isRefreshingWatchId.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf("scans") }
    var showClearDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var targetEditItem by remember { mutableStateOf<WatchlistItemDoc?>(null) }

    val filteredScans = remember(scans, searchQuery, selectedCategory) {
        val q = searchQuery.trim()
        scans.filter { s ->
            val catOk = selectedCategory == "All" || s.category.equals(selectedCategory, ignoreCase = true)
            val queryOk = q.isBlank() ||
                s.gadgetName.contains(q, ignoreCase = true) ||
                s.brand.contains(q, ignoreCase = true) ||
                s.model.contains(q, ignoreCase = true)
            catOk && queryOk
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeTab == "scans") "Scan History" else "Price Watchlist",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (activeTab == "scans") {
                                if (scans.isEmpty()) "No saved valuations yet" else "${filteredScans.size} of ${scans.size} saved in cloud"
                            } else {
                                if (watchlist.isEmpty()) "Track gadgets over time" else "${watchlist.size} watched gadget(s)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (activeTab == "scans" && scans.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val header = "Date,Gadget,Brand,Category,Condition,UK Used Min,UK Used Max,Fairly Used Min,Fairly Used Max,Adjusted Min,Adjusted Max,Trend,Confidence"
                                    val rows = filteredScans.joinToString("\n") { s ->
                                        listOf(
                                            csvEscape(formatTimestampDate(s.createdAt?.toDate()?.time)),
                                            csvEscape(s.gadgetName),
                                            csvEscape(s.brand),
                                            csvEscape(s.category),
                                            csvEscape(s.physicalCondition),
                                            s.ukUsedMin.toString(),
                                            s.ukUsedMax.toString(),
                                            s.fairlyUsedMin.toString(),
                                            s.fairlyUsedMax.toString(),
                                            s.adjustedMin.toString(),
                                            s.adjustedMax.toString(),
                                            csvEscape(s.marketTrend),
                                            s.confidenceScore.toString()
                                        ).joinToString(",")
                                    }
                                    runCatching {
                                        exportCsvReport(
                                            context = context,
                                            filename = "gadget_valuer_history.csv",
                                            csvContent = "$header\n$rows\n",
                                            chooserTitle = "Export Valuation History CSV"
                                        )
                                    }.onFailure {
                                        viewModel.emitMessage("Could not export CSV report.")
                                    }
                                },
                                modifier = Modifier.testTag("export_history_csv_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Export CSV",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { showClearDialog = true },
                                modifier = Modifier.testTag("clear_all_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear all history",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Segmented Toggle: Scans | Watchlist
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = activeTab == "scans",
                        onClick = { activeTab = "scans" },
                        leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Scans (${scans.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("history_tab_scans")
                    )
                    FilterChip(
                        selected = activeTab == "watchlist",
                        onClick = { activeTab = "watchlist" },
                        leadingIcon = { Icon(Icons.Default.Timeline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Watchlist (${watchlist.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("history_tab_watchlist")
                    )
                }
            }

            if (activeTab == "scans") {
                if (scans.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search gadget name or brand...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_search_input")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("All", "Phone", "Laptop", "Tablet", "Smartwatch").forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat) },
                                        modifier = Modifier.testTag("history_cat_${cat.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                if (scans.isEmpty()) {
                    item {
                        EmptyHistoryCard(
                            icon = Icons.Default.History,
                            message = "Your saved gadget valuations will appear here across devices.",
                            cta = "Scan a Gadget",
                            onCta = { viewModel.switchTab(AppRoutes.SCAN) }
                        )
                    }
                } else if (filteredScans.isEmpty()) {
                    item {
                        EmptyHistoryCard(
                            icon = Icons.Default.Search,
                            message = "No scans match your search or category filter.",
                            cta = "Clear Filters",
                            onCta = {
                                searchQuery = ""
                                selectedCategory = "All"
                            }
                        )
                    }
                } else {
                    items(filteredScans, key = { it.id }) { scan ->
                        ScanHistoryCard(
                            scan = scan,
                            onViewDetails = { viewModel.openScanDetail(scan) },
                            onDelete = { viewModel.deleteScan(scan.id) }
                        )
                    }
                }
            } else {
                if (watchlist.isEmpty()) {
                    item {
                        EmptyHistoryCard(
                            icon = Icons.Default.Timeline,
                            message = "Tap Watch Price on any valuation result or saved scan to track NGN market trends over time.",
                            cta = "Value a Gadget",
                            onCta = { viewModel.switchTab(AppRoutes.SCAN) }
                        )
                    }
                } else {
                    items(watchlist, key = { it.id }) { watch ->
                        WatchlistCard(
                            item = watch,
                            isRefreshing = refreshingWatchId == watch.id,
                            onRefresh = { viewModel.refreshWatchlistPrice(watch) },
                            onEditTarget = { targetEditItem = watch },
                            onDelete = { viewModel.deleteWatchlistItem(watch.id) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all scan history?") },
            text = { Text("This will permanently remove all ${scans.size} saved valuations from your account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllScans()
                        showClearDialog = false
                    }
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    val editingTarget = targetEditItem
    if (editingTarget != null) {
        var amountText by remember(editingTarget.id) {
            mutableStateOf(editingTarget.targetPriceNgn?.takeIf { it > 0L }?.toString().orEmpty())
        }
        AlertDialog(
            onDismissRequest = { targetEditItem = null },
            title = { Text("Target Price Alert") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Get highlighted and alerted when ${editingTarget.gadgetName} drops to or below your target UK Used price.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(9) },
                        label = { Text("Target price (NGN)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watchlist_target_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = amountText.toLongOrNull()?.takeIf { it > 0L }
                        viewModel.updateWatchlistTargetPrice(editingTarget.id, parsed)
                        targetEditItem = null
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Save Target")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (editingTarget.targetPriceNgn != null) {
                        TextButton(
                            onClick = {
                                viewModel.updateWatchlistTargetPrice(editingTarget.id, null)
                                targetEditItem = null
                            }
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { targetEditItem = null }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun EmptyHistoryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    cta: String,
    onCta: () -> Unit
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
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onCta,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(cta)
            }
        }
    }
}

@Composable
private fun WatchlistCard(
    item: WatchlistItemDoc,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onEditTarget: () -> Unit,
    onDelete: () -> Unit
) {
    val target = item.targetPriceNgn?.takeIf { it > 0L }
    val ukMid = (item.latestUkMin + item.latestUkMax) / 2L
    val isTargetHit = target != null && (item.latestUkMin <= target || ukMid <= target)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            if (isTargetHit) 1.5.dp else 1.dp,
            if (isTargetHit) TrendRising else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("watchlist_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${item.brand} • ${item.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (isTargetHit) {
                            Surface(
                                color = TrendRisingSoft,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "Target Hit!",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TrendRising,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = item.gadgetName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Updated ${formatTimestampDate(item.updatedAt?.toDate()?.time)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_watch_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove from watchlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "UK Used: ${formatNairaRange(item.latestUkMin, item.latestUkMax)}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Fairly Used: ${formatNairaRange(item.latestFairlyMin, item.latestFairlyMax)}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MarketTrendBadge(trend = item.marketTrend)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = target != null,
                    onClick = onEditTarget,
                    leadingIcon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        Text(
                            text = if (target != null) "Target: ${formatNaira(target)}" else "Set Target Alert",
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isTargetHit) TrendRisingSoft else MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = if (isTargetHit) TrendRising else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("edit_target_${item.id}")
                )
            }

            PriceTrendLineChart(pricePoints = item.pricePoints)

            Button(
                onClick = onRefresh,
                enabled = !isRefreshing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("refresh_watch_${item.id}")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Refreshing Live Price...")
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh Price Snapshot")
                }
            }
        }
    }
}

@Composable
private fun ScanHistoryCard(
    scan: GadgetScanDoc,
    onViewDetails: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb = rememberDecodedBitmap(scan.thumbnailBase64)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_card_${scan.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = scan.gadgetName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Smartphone,
                            contentDescription = scan.category,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = scan.gadgetName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatTimestampDate(scan.createdAt?.toDate()?.time),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "UK Used: ${formatNairaRange(scan.ukUsedMin, scan.ukUsedMax)}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Fairly Used: ${formatNairaRange(scan.fairlyUsedMin, scan.fairlyUsedMax)}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_scan_${scan.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete scan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ConfidenceBadge(score = scan.confidenceScore)
                    MarketTrendBadge(trend = scan.marketTrend)
                }
                OutlinedButton(
                    onClick = onViewDetails,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("view_scan_details_${scan.id}")
                ) {
                    Text("View Details")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanDetailScreen(viewModel: MainViewModel) {
    val scan by viewModel.selectedScanDetail.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val item = scan

    Box(modifier = Modifier.fillMaxSize()) {
        if (item == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Scan not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Box
        }

        val thumb = rememberDecodedBitmap(item.thumbnailBase64)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { viewModel.popBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Saved Valuation",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.deleteScan(item.id) }) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete scan",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = item.gadgetName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${item.brand} • ${item.category} • ${formatTimestampDate(item.createdAt?.toDate()?.time)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = item.gadgetName,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                if (item.estimatedSpecs.isNotBlank()) {
                    Text(
                        text = item.estimatedSpecs,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConfidenceBadge(score = item.confidenceScore)
                    MarketTrendBadge(trend = item.marketTrend)
                }
            }

            PriceCard("UK USED PRICE RANGE (NGN)", "Foreign-used Grade A/B", item.ukUsedMin, item.ukUsedMax, highlighted = true)
            PriceCard("FAIRLY USED PRICE RANGE (NGN)", "Locally used in Nigeria", item.fairlyUsedMin, item.fairlyUsedMax)
            if (item.adjustedMin > 0 && item.adjustedMax > 0) {
                PriceCard(
                    "SAVED ADJUSTED ESTIMATE",
                    item.physicalCondition,
                    item.adjustedMin,
                    item.adjustedMax
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.prefillCompare(item.gadgetName) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Compare")
                }
                Button(
                    onClick = {
                        val msg = buildShareMessage(
                            name = item.gadgetName,
                            brand = item.brand,
                            category = item.category,
                            confidence = item.confidenceScore,
                            ukMin = item.ukUsedMin,
                            ukMax = item.ukUsedMax,
                            fairlyMin = item.fairlyUsedMin,
                            fairlyMax = item.fairlyUsedMax,
                            trend = item.marketTrend,
                            advice = item.resaleAdvice,
                            adjustedMin = item.adjustedMin.takeIf { it > 0 },
                            adjustedMax = item.adjustedMax.takeIf { it > 0 },
                            selectedCondition = item.physicalCondition
                        )
                        shareText(context, msg, "Share Valuation")
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.addToWatchlist(
                            name = item.gadgetName,
                            brand = item.brand,
                            category = item.category,
                            ukMin = item.ukUsedMin,
                            ukMax = item.ukUsedMax,
                            fairlyMin = item.fairlyUsedMin,
                            fairlyMax = item.fairlyUsedMax,
                            trend = item.marketTrend
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_watch_price_button")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Watch Price", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        exportValuationCardImage(
                            context = context,
                            deviceName = item.gadgetName,
                            brand = item.brand,
                            category = item.category,
                            confidenceScore = item.confidenceScore,
                            marketTrend = item.marketTrend,
                            ukMin = item.ukUsedMin,
                            ukMax = item.ukUsedMax,
                            fairlyMin = item.fairlyUsedMin,
                            fairlyMax = item.fairlyUsedMax,
                            adjustedLabel = item.physicalCondition.takeIf { item.adjustedMin > 0 },
                            adjustedMin = item.adjustedMin.takeIf { it > 0 },
                            adjustedMax = item.adjustedMax.takeIf { it > 0 }
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_export_png_button")
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Receipt PNG", maxLines = 1)
                }
            }

            if (item.resaleAdvice.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = TrendRising, modifier = Modifier.size(18.dp))
                            Text("Resale Advice", fontWeight = FontWeight.Bold)
                        }
                        Text(item.resaleAdvice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (item.commonIssues.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(18.dp))
                            Text("Common Issues", fontWeight = FontWeight.Bold)
                        }
                        item.commonIssues.forEach { issue ->
                            Text("• $issue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            ExpandedDiagnosticsCard(
                brand = item.brand,
                category = item.category,
                ukMin = item.ukUsedMin,
                ukMax = item.ukUsedMax,
                deviceName = item.gadgetName
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
