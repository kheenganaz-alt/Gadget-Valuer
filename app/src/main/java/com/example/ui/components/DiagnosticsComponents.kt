package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.TrendFalling
import com.example.ui.theme.TrendRising
import com.example.ui.theme.TrendRisingSoft
import com.example.ui.theme.TrendFallingSoft
import kotlin.math.roundToLong

/**
 * Validates standard 15-digit IMEI numbers using the Luhn checksum algorithm (fully offline).
 */
fun isValidImeiLuhn(raw: String): Boolean {
    val digits = raw.filter { it.isDigit() }
    if (digits.length != 15) return false
    var sum = 0
    for (i in 0 until 15) {
        var d = digits[i] - '0'
        if (i % 2 == 1) {
            d *= 2
            if (d > 9) d -= 9
        }
        sum += d
    }
    return sum % 10 == 0
}

private data class HubSpread(val cityState: String, val multiplier: Double, val note: String)

private val NIGERIAN_HUB_SPREADS = listOf(
    HubSpread("Lagos (Ikeja / CV)", 1.00, "Baseline supply hub"),
    HubSpread("FCT (Abuja / Wuse)", 1.04, "Higher retail margin"),
    HubSpread("Rivers (Port Harcourt)", 1.05, "Strong oil-city demand"),
    HubSpread("Oyo (Ibadan)", 0.99, "Competitive student market"),
    HubSpread("Kano", 0.98, "High wholesale volume"),
    HubSpread("Niger (Minna)", 1.02, "Transit & retail markup")
)

private data class InspectionItem(
    val id: String,
    val label: String,
    val deductionPct: Double
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandedDiagnosticsCard(
    brand: String,
    category: String,
    ukMin: Long,
    ukMax: Long,
    deviceName: String = "Gadget"
) {
    val context = LocalContext.current
    var imeiInput by remember { mutableStateOf("") }
    val digitsOnly = remember(imeiInput) { imeiInput.filter { it.isDigit() } }
    val imeiStatus = remember(digitsOnly) {
        when {
            digitsOnly.isEmpty() -> null
            digitsOnly.length < 15 -> false to "Enter all 15 digits (dial *#06# on phones)"
            isValidImeiLuhn(digitsOnly) -> true to "Valid 15-digit IMEI format (Luhn checksum passed)"
            else -> false to "Invalid IMEI checksum — verify device sticker & box carefully"
        }
    }

    val inspectionItems = remember(category) {
        when (category.lowercase()) {
            "laptop" -> listOf(
                InspectionItem("serial", "BIOS serial matches underside sticker", 0.08),
                InspectionItem("screen", "Screen free of bright spots, dead pixels or tint", 0.14),
                InspectionItem("battery", "Battery cycle count & charger wattage verified", 0.10),
                InspectionItem("ports", "Keyboard backlight, hinge & all ports work", 0.08)
            )
            "tablet" -> listOf(
                InspectionItem("touch", "Touch responsiveness works across all four corners", 0.12),
                InspectionItem("display", "Original display brightness & adaptive color", 0.10),
                InspectionItem("lock", "iCloud / Google FRP account signed out completely", 0.25)
            )
            "smartwatch" -> listOf(
                InspectionItem("pair", "Pairs cleanly with your own phone", 0.15),
                InspectionItem("sensors", "Back glass sensors free of cracks or fogging", 0.10),
                InspectionItem("serial", "Serial matches strap rail engraving", 0.08)
            )
            else -> listOf(
                InspectionItem("screen", "TrueTone / Auto-Brightness & OLED blacks verified", 0.15),
                InspectionItem("imei", "SIM-slot / settings IMEI matches body & box (*#06#)", 0.10),
                InspectionItem("camera", "0.5x / 1x / 3x cameras & FaceID / Fingerprint pass", 0.12),
                InspectionItem("lock", "iCloud / Google FRP / MDM Lock completely removed", 0.25)
            )
        }
    }

    val passedMap = remember(category) {
        mutableStateMapOf<String, Boolean>().apply {
            inspectionItems.forEach { put(it.id, true) }
        }
    }

    val totalDeductionPct = inspectionItems
        .filter { passedMap[it.id] == false }
        .sumOf { it.deductionPct }
        .coerceAtMost(0.55)
    val multiplier = (1.0 - totalDeductionPct).coerceAtLeast(0.45)
    val offerMin = (ukMin * multiplier).roundToLong().coerceAtLeast(1_000L)
    val offerMax = (ukMax * multiplier).roundToLong().coerceAtLeast(offerMin)
    val avgDeductionNgn = (((ukMin + ukMax) / 2.0) * totalDeductionPct).roundToLong()

    val warrantyLinks = remember(brand) {
        val lower = brand.lowercase()
        when {
            "apple" in lower -> listOf("Apple Coverage Check" to "https://checkcoverage.apple.com/")
            "samsung" in lower -> listOf("Samsung Warranty Support" to "https://www.samsung.com/africa_en/support/warranty/")
            "hp" in lower -> listOf("HP Warranty Check" to "https://support.hp.com/check-warranty")
            "dell" in lower -> listOf("Dell Service Tag Check" to "https://www.dell.com/support/home/")
            "lenovo" in lower -> listOf("Lenovo Warranty Lookup" to "https://pcsupport.lenovo.com/warrantylookup")
            else -> listOf(
                "Apple Coverage" to "https://checkcoverage.apple.com/",
                "HP Warranty" to "https://support.hp.com/check-warranty",
                "Dell Support" to "https://www.dell.com/support/home/"
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // State-by-State Price Guide
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.LocationCity, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("State-by-State UK Used Estimate", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Typical regional hub spread based on Nigerian supply & logistics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NIGERIAN_HUB_SPREADS.forEach { hub ->
                    val estMin = (ukMin * hub.multiplier).roundToLong().coerceAtLeast(1_000L)
                    val estMax = (ukMax * hub.multiplier).roundToLong().coerceAtLeast(estMin)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(hub.cityState, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(hub.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = formatNairaRange(estMin, estMax),
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // IMEI & Warranty Toolkit
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("IMEI Validator & Warranty Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = imeiInput,
                    onValueChange = { if (it.length <= 18) imeiInput = it },
                    label = { Text("Enter 15-digit IMEI to validate format") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (imeiStatus != null) {
                    val (ok, text) = imeiStatus
                    Surface(
                        color = if (ok) TrendRisingSoft else TrendFallingSoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (ok) TrendRising else TrendFalling,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(text, style = MaterialTheme.typography.bodySmall, color = if (ok) TrendRising else TrendFalling)
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    warrantyLinks.forEach { (label, url) ->
                        OutlinedButton(
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(label)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // Interactive Authenticity Checklist & Fair-Offer Builder
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("Interactive Inspection & Fair Offer ($category)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Uncheck any issue found during physical inspection to compute a fair-offer range.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                inspectionItems.forEach { item ->
                    val checked = passedMap[item.id] ?: true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { passedMap[item.id] = !checked }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { passedMap[item.id] = it },
                            modifier = Modifier.testTag("inspect_check_${item.id}")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (checked) FontWeight.Normal else FontWeight.SemiBold,
                                color = if (checked) MaterialTheme.colorScheme.onSurface else TrendFalling
                            )
                            if (!checked) {
                                val pct = (item.deductionPct * 100).toInt()
                                Text(
                                    text = "Issue noted: -$pct% fair-value deduction",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrendFalling
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (totalDeductionPct == 0.0) "Suggested Offer (All Checks Passed)" else "Adjusted Fair Offer (-${(totalDeductionPct * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = formatNairaRange(offerMin, offerMax),
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (avgDeductionNgn > 0L) {
                            Text(
                                text = "Estimated deduction: ~${formatNaira(avgDeductionNgn)} off baseline midpoint",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val failedNotes = inspectionItems
                            .filter { passedMap[it.id] == false }
                            .joinToString("\n") { "• ${it.label} (-${(it.deductionPct * 100).toInt()}%)" }
                        val message = buildString {
                            append("Hi! Based on current Nigerian market value for *$deviceName* (UK Used baseline: ${formatNairaRange(ukMin, ukMax)}), ")
                            if (failedNotes.isBlank()) {
                                append("all quick checks passed.\n")
                            } else {
                                append("I noted these items during inspection:\n$failedNotes\n")
                            }
                            append("My fair offer range is *${formatNairaRange(offerMin, offerMax)}*.\n")
                            append("Let me know if this works for you — valued with Gadget Valuer NG.")
                        }
                        shareText(context, message, "Send Fair Offer")
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("send_fair_offer_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Fair Offer (WhatsApp / Share)")
                }
            }
        }
    }
}

/**
 * Native Compose Canvas line chart rendering NGN UK Used & Fairly Used midpoint history.
 */
@Composable
fun PriceTrendLineChart(
    pricePoints: List<String>,
    modifier: Modifier = Modifier
) {
    val parsed = remember(pricePoints) {
        pricePoints.mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size >= 3) {
                val uk = parts[1].toLongOrNull() ?: return@mapNotNull null
                val fairly = parts[2].toLongOrNull() ?: return@mapNotNull null
                uk to fairly
            } else null
        }
    }

    if (parsed.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            Text("Refresh price once to start building chart history.", style = MaterialTheme.typography.bodySmall)
        }
        return
    }

    val ukColor = MaterialTheme.colorScheme.primary
    val fairlyColor = TrendRising
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val minVal = remember(parsed) { parsed.minOf { minOf(it.first, it.second) }.coerceAtLeast(0L) }
    val maxVal = remember(parsed) { parsed.maxOf { maxOf(it.first, it.second) }.coerceAtLeast(minVal + 10_000L) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot(ukColor, "UK Used midpoint")
            LegendDot(fairlyColor, "Fairly Used midpoint")
        }
        Canvas(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            val w = size.width
            val h = size.height
            val range = (maxVal - minVal).toFloat().coerceAtLeast(1f)

            // Horizontal reference lines
            repeat(3) { idx ->
                val y = h * idx / 2f
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
            }

            fun xAt(i: Int): Float = if (parsed.size == 1) w / 2f else w * i / (parsed.size - 1).toFloat()
            fun yAt(v: Long): Float = h - ((v - minVal).toFloat() / range) * h

            if (parsed.size > 1) {
                val ukPath = Path().apply {
                    parsed.forEachIndexed { i, pair ->
                        val x = xAt(i)
                        val y = yAt(pair.first)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                val fairlyPath = Path().apply {
                    parsed.forEachIndexed { i, pair ->
                        val x = xAt(i)
                        val y = yAt(pair.second)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(ukPath, ukColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
                drawPath(fairlyPath, fairlyColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }

            parsed.forEachIndexed { i, pair ->
                val x = xAt(i)
                drawCircle(ukColor, radius = 7f, center = Offset(x, yAt(pair.first)))
                drawCircle(fairlyColor, radius = 7f, center = Offset(x, yAt(pair.second)))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatNaira(minVal), fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${parsed.size} snapshot(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatNaira(maxVal), fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(modifier = Modifier.size(8.dp)) { drawCircle(color) }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
