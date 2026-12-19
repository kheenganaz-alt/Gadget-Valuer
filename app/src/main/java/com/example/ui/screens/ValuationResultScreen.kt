package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.GadgetValuationResult
import com.example.ui.ConditionAdjustmentState
import com.example.ui.MainViewModel
import com.example.ui.ValuationUiState
import com.example.ui.components.ConfidenceBadge
import com.example.ui.components.ExpandedDiagnosticsCard
import com.example.ui.components.MarketTrendBadge
import com.example.ui.components.PriceCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.exportValuationCardImage
import com.example.ui.components.formatNairaRange
import com.example.ui.components.shareText
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberSoft
import com.example.ui.theme.TrendRising
import com.example.ui.theme.WhatsAppGreen

@Composable
fun ValuationResultScreen(viewModel: MainViewModel) {
    val uiState by viewModel.valuationUiState.collectAsStateWithLifecycle()
    val bitmap by viewModel.capturedBitmap.collectAsStateWithLifecycle()
    val conditionState by viewModel.conditionState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingScan.collectAsStateWithLifecycle()
    val savedId by viewModel.lastSavedScanId.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = { viewModel.popBack() },
                    modifier = Modifier.testTag("result_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Valuation Result",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            when (val state = uiState) {
                is ValuationUiState.Idle -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Scan or search a gadget to see its Nigerian market valuation.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }

                is ValuationUiState.Loading -> {
                    ValuationLoadingView(label = state.label)
                }

                is ValuationUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Valuation failed",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { viewModel.retryCurrentValuation() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("result_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Retry Valuation")
                        }
                    }
                }

                is ValuationUiState.Success -> {
                    val result = state.result
                    val (adjMin, adjMax) = viewModel.computeAdjustedRange(result, conditionState)
                    ResultSuccessContent(
                        result = result,
                        bitmap = bitmap,
                        conditionState = conditionState,
                        adjustedMin = adjMin,
                        adjustedMax = adjMax,
                        isSaving = isSaving,
                        isSaved = savedId != null,
                        onConditionChange = viewModel::updateCondition,
                        onToggleCharger = viewModel::toggleCharger,
                        onToggleReceipt = viewModel::toggleReceipt,
                        onToggleScreen = viewModel::toggleScreenIntact,
                        onToggleBattery = viewModel::toggleBatteryNormal,
                        onSave = viewModel::saveCurrentScan,
                        onWatchPrice = {
                            viewModel.addToWatchlist(
                                name = result.name,
                                brand = result.brand,
                                category = result.category,
                                ukMin = result.ukUsedMin,
                                ukMax = result.ukUsedMax,
                                fairlyMin = result.fairlyUsedMin,
                                fairlyMax = result.fairlyUsedMax,
                                trend = result.marketTrend
                            )
                        },
                        onCompare = { viewModel.prefillCompare(result.name) },
                        onCompareWithAlt = { alt -> viewModel.prefillCompare(result.name, alt) },
                        onExportReceipt = {
                            exportValuationCardImage(
                                context = context,
                                deviceName = result.name,
                                brand = result.brand,
                                category = result.category,
                                confidenceScore = result.confidenceScore,
                                marketTrend = result.marketTrend,
                                ukMin = result.ukUsedMin,
                                ukMax = result.ukUsedMax,
                                fairlyMin = result.fairlyUsedMin,
                                fairlyMax = result.fairlyUsedMax,
                                adjustedLabel = conditionState.selectedCondition,
                                adjustedMin = adjMin,
                                adjustedMax = adjMax
                            )
                        },
                        onShare = {
                            val summary = buildShareMessage(
                                name = result.name,
                                brand = result.brand,
                                category = result.category,
                                confidence = result.confidenceScore,
                                ukMin = result.ukUsedMin,
                                ukMax = result.ukUsedMax,
                                fairlyMin = result.fairlyUsedMin,
                                fairlyMax = result.fairlyUsedMax,
                                trend = result.marketTrend,
                                advice = result.resaleAdvice,
                                adjustedMin = adjMin,
                                adjustedMax = adjMax,
                                selectedCondition = conditionState.selectedCondition
                            )
                            shareText(context, summary, "Share Valuation")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ValuationLoadingView(label: String) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val scale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulse_scale"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(92.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                imageVector = Icons.Default.DocumentScanner,
                contentDescription = "Scanning",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Checking UK Used & Fairly Used NGN ranges, market trend, and inspection tips.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        CircularProgressIndicator(strokeWidth = 3.dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultSuccessContent(
    result: GadgetValuationResult,
    bitmap: android.graphics.Bitmap?,
    conditionState: ConditionAdjustmentState,
    adjustedMin: Long,
    adjustedMax: Long,
    isSaving: Boolean,
    isSaved: Boolean,
    onConditionChange: (String) -> Unit,
    onToggleCharger: (Boolean) -> Unit,
    onToggleReceipt: (Boolean) -> Unit,
    onToggleScreen: (Boolean) -> Unit,
    onToggleBattery: (Boolean) -> Unit,
    onSave: () -> Unit,
    onWatchPrice: () -> Unit,
    onCompare: () -> Unit,
    onCompareWithAlt: (String) -> Unit,
    onExportReceipt: () -> Unit,
    onShare: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Identity Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = result.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
                Text(
                    text = "${result.brand} • ${result.category}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = result.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (result.model.isNotBlank() && !result.name.contains(result.model, ignoreCase = true)) {
                    Text(
                        text = "Model: ${result.model}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (result.estimatedSpecs.isNotBlank()) {
                    Text(
                        text = result.estimatedSpecs,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConfidenceBadge(score = result.confidenceScore)
                    MarketTrendBadge(trend = result.marketTrend)
                }
            }
        }

        // Price Cards
        PriceCard(
            title = "UK USED PRICE RANGE (NGN)",
            subtitle = "Foreign-used Grade A/B clean unit",
            min = result.ukUsedMin,
            max = result.ukUsedMax,
            highlighted = true
        )
        PriceCard(
            title = "FAIRLY USED PRICE RANGE (NGN)",
            subtitle = "Locally used in Nigeria, normal wear",
            min = result.fairlyUsedMin,
            max = result.fairlyUsedMax,
            highlighted = false
        )

        // Interactive Condition Adjustment
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Adjust for actual condition",
                    subtitle = "Tailor the estimate to your exact device"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("UK Used (Clean)", "UK Used (Good)", "Fairly Used").forEach { cond ->
                        FilterChip(
                            selected = conditionState.selectedCondition == cond,
                            onClick = { onConditionChange(cond) },
                            label = { Text(cond) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
                ConditionSwitchRow("Original charger / cable included", conditionState.hasOriginalCharger, onToggleCharger)
                ConditionSwitchRow("Purchase receipt or box available", conditionState.hasReceipt, onToggleReceipt)
                ConditionSwitchRow("Screen intact (no cracks or dead lines)", conditionState.screenIntact, onToggleScreen)
                ConditionSwitchRow("Battery health normal / holds charge", conditionState.batteryNormal, onToggleBattery)

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "ESTIMATED VALUE (${conditionState.selectedCondition.uppercase()})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatNairaRange(adjustedMin, adjustedMax),
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSave,
                enabled = !isSaving && !isSaved,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("save_scan_button")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isSaved) "Saved" else if (isSaving) "Saving..." else "Save Scan")
            }
            OutlinedButton(
                onClick = onCompare,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("compare_this_gadget_button")
            ) {
                Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Compare")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onWatchPrice,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("watch_price_button")
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Watch Price", maxLines = 1)
            }
            OutlinedButton(
                onClick = onExportReceipt,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_receipt_png_button")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Receipt PNG", maxLines = 1)
            }
        }

        Button(
            onClick = onShare,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("share_whatsapp_button")
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Share Valuation Text (WhatsApp / Copy)", fontWeight = FontWeight.Bold)
        }

        // Resale Advice
        if (result.resaleAdvice.isNotBlank()) {
            InfoTextCard(
                icon = Icons.Default.Lightbulb,
                title = "Best Resale Advice",
                body = result.resaleAdvice,
                accentColor = TrendRising
            )
        }

        // Condition Factors
        if (result.conditionFactors.isNotEmpty()) {
            BulletListCard(
                icon = Icons.Default.CheckCircle,
                title = "Condition Factors Affecting Price",
                items = result.conditionFactors,
                accentColor = MaterialTheme.colorScheme.primary
            )
        }

        // Common Issues
        if (result.commonIssues.isNotEmpty()) {
            BulletListCard(
                icon = Icons.Default.WarningAmber,
                title = "Common Issues to Check",
                items = result.commonIssues,
                accentColor = StatusAmber
            )
        }

        // Local Market Analysis
        if (result.localMarketAnalysis.isNotBlank()) {
            InfoTextCard(
                icon = Icons.Default.Smartphone,
                title = "Nigerian Market Demand",
                body = result.localMarketAnalysis,
                accentColor = MaterialTheme.colorScheme.primary
            )
        }

        // Diagnostic Checklist
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(title = "Buyer & Seller Inspection Checklist")
                if (result.screenVerificationTips.isNotBlank()) {
                    DiagnosticItem(Icons.Default.Smartphone, "Screen Check", result.screenVerificationTips)
                }
                if (result.batteryInspectionTips.isNotBlank()) {
                    DiagnosticItem(Icons.Default.BatteryChargingFull, "Battery Check", result.batteryInspectionTips)
                }
                if (result.lockVerificationTips.isNotBlank()) {
                    DiagnosticItem(Icons.Default.LockOpen, "Lock & Account Check", result.lockVerificationTips)
                }
                if (result.standardRepairsWarning.isNotBlank()) {
                    Surface(
                        color = StatusAmberSoft,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = result.standardRepairsWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }
            }
        }

        // Expanded Regional Prices, Luhn IMEI Validator, Warranty & Authenticity Checklist
        ExpandedDiagnosticsCard(
            brand = result.brand,
            category = result.category,
            ukMin = result.ukUsedMin,
            ukMax = result.ukUsedMax,
            deviceName = result.name
        )

        // Similar Alternatives
        if (result.similarAlternatives.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Similar Alternatives",
                        subtitle = "Tap any gadget to compare it side by side"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        result.similarAlternatives.forEach { alt ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.clickable { onCompareWithAlt(alt) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = alt,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.CompareArrows,
                                        contentDescription = "Compare with $alt",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ConditionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoTextCard(
    icon: ImageVector,
    title: String,
    body: String,
    accentColor: Color
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BulletListCard(
    icon: ImageVector,
    title: String,
    items: List<String>,
    accentColor: Color
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items.forEach { item ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticItem(icon: ImageVector, label: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun buildShareMessage(
    name: String,
    brand: String,
    category: String,
    confidence: Int,
    ukMin: Long,
    ukMax: Long,
    fairlyMin: Long,
    fairlyMax: Long,
    trend: String,
    advice: String,
    adjustedMin: Long? = null,
    adjustedMax: Long? = null,
    selectedCondition: String? = null
): String = buildString {
    appendLine("Gadget Valuer NG Report")
    appendLine("Device: $name ($brand • $category)")
    appendLine("Confidence: $confidence% | Market trend: ${trend.replaceFirstChar { it.uppercase() }}")
    appendLine("UK Used: ${formatNairaRange(ukMin, ukMax)}")
    appendLine("Fairly Used: ${formatNairaRange(fairlyMin, fairlyMax)}")
    if (adjustedMin != null && adjustedMax != null && !selectedCondition.isNullOrBlank()) {
        appendLine("Adjusted ($selectedCondition): ${formatNairaRange(adjustedMin, adjustedMax)}")
    }
    if (advice.isNotBlank()) {
        appendLine("Resale advice: $advice")
    }
    append("Valued via Gadget Valuer NG")
}
