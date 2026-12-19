package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.TrendFalling
import com.example.ui.theme.TrendFallingSoft
import com.example.ui.theme.TrendRising
import com.example.ui.theme.TrendRisingSoft
import com.example.ui.theme.TrendStable
import com.example.ui.theme.TrendStableSoft
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatNaira(amount: Long): String {
    val formatter = NumberFormat.getIntegerInstance(Locale("en", "NG"))
    return "₦${formatter.format(amount)}"
}

fun formatNairaRange(min: Long, max: Long): String =
    "${formatNaira(min)} – ${formatNaira(max)}"

fun formatTimestampDate(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "Just now"
    val sdf = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.ENGLISH)
    return sdf.format(Date(epochMillis))
}

fun decodeUriToBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap {
    val resolver = context.contentResolver
    if (Build.VERSION.SDK_INT >= 28) {
        try {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                if (w > maxDim || h > maxDim) {
                    val ratio = w.toFloat() / h.toFloat()
                    val tw = if (w > h) maxDim else (maxDim * ratio).toInt().coerceAtLeast(1)
                    val th = if (w > h) (maxDim / ratio).toInt().coerceAtLeast(1) else maxDim
                    decoder.setTargetSize(tw, th)
                }
            }
        } catch (_: Throwable) {
            // Fall through to BitmapFactory
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openFileDescriptor(uri, "r")?.use { fd ->
        BitmapFactory.decodeFileDescriptor(fd.fileDescriptor, null, bounds)
    }
    var sampleSize = 1
    while ((bounds.outWidth / 2) / sampleSize >= maxDim && (bounds.outHeight / 2) / sampleSize >= maxDim) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = resolver.openFileDescriptor(uri, "r")?.use { fd ->
        BitmapFactory.decodeFileDescriptor(fd.fileDescriptor, null, decodeOpts)
    } ?: resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
    } ?: throw IllegalStateException("Could not decode the selected image.")

    return if (decoded.width > maxDim || decoded.height > maxDim) {
        val ratio = decoded.width.toFloat() / decoded.height.toFloat()
        val tw = if (decoded.width > decoded.height) maxDim else (maxDim * ratio).toInt().coerceAtLeast(1)
        val th = if (decoded.width > decoded.height) (maxDim / ratio).toInt().coerceAtLeast(1) else maxDim
        Bitmap.createScaledBitmap(decoded, tw, th, true)
    } else {
        decoded
    }
}

fun encodeBitmapThumbnailBase64(bitmap: Bitmap?, maxDim: Int = 260, quality: Int = 62): String? {
    if (bitmap == null) return null
    return try {
        val w = bitmap.width
        val h = bitmap.height
        val ratio = w.toFloat() / h.toFloat()
        val tw = if (w > h) maxDim else (maxDim * ratio).toInt().coerceAtLeast(1)
        val th = if (w > h) (maxDim / ratio).toInt().coerceAtLeast(1) else maxDim
        val scaled = Bitmap.createScaledBitmap(bitmap, tw, th, true)
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        encoded.takeIf { it.length <= 190_000 }
    } catch (_: Throwable) {
        null
    }
}

fun decodeBase64ToBitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Throwable) {
        null
    }
}

fun readUriDisplayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        } ?: "verification_doc"
    } catch (_: Exception) {
        "verification_doc"
    }
}

fun readUriBase64Capped(context: Context, uri: Uri, maxRawBytes: Int = 240_000): String? {
    return try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.readBytes()
        } ?: return null
        if (bytes.size > maxRawBytes) return null
        Base64.encodeToString(bytes, Base64.NO_WRAP).takeIf { it.length <= 340_000 }
    } catch (_: Throwable) {
        null
    }
}

fun shareText(context: Context, text: String, title: String = "Share Gadget Valuation") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

fun openWhatsApp(context: Context, phoneNumber: String, message: String? = null) {
    val digits = phoneNumber.replace("+", "").replace(" ", "").replace("-", "").trim()
    val url = buildString {
        append("https://api.whatsapp.com/send?phone=$digits")
        if (!message.isNullOrBlank()) {
            append("&text=${Uri.encode(message)}")
        }
    }
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

fun dialPhone(context: Context, phoneNumber: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phoneNumber.trim()}")))
    }
}

@Composable
fun MarketTrendBadge(trend: String, modifier: Modifier = Modifier) {
    val normalized = trend.lowercase()
    val (bg, fg, icon, label) = when (normalized) {
        "rising" -> Quad(TrendRisingSoft, TrendRising, Icons.AutoMirrored.Filled.TrendingUp, "Rising")
        "falling" -> Quad(TrendFallingSoft, TrendFalling, Icons.AutoMirrored.Filled.TrendingDown, "Falling")
        else -> Quad(TrendStableSoft, TrendStable, Icons.AutoMirrored.Filled.TrendingFlat, "Stable")
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ConfidenceBadge(score: Int, modifier: Modifier = Modifier) {
    val safeScore = score.coerceIn(0, 100)
    val bg = when {
        safeScore >= 80 -> MaterialTheme.colorScheme.primaryContainer
        safeScore >= 55 -> TrendStableSoft
        else -> Color(0xFFFEF3C7)
    }
    val fg = when {
        safeScore >= 80 -> MaterialTheme.colorScheme.primary
        safeScore >= 55 -> TrendStable
        else -> Color(0xFFB45309)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = "$safeScore% match",
            color = fg,
            fontFamily = JetBrainsMonoFont,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun VerifiedShopBadge(verified: Boolean, modifier: Modifier = Modifier) {
    if (verified) {
        Surface(
            color = TrendRisingSoft,
            shape = RoundedCornerShape(999.dp),
            modifier = modifier
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = "Verified shop",
                    tint = TrendRising,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Verified",
                    color = TrendRising,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PriceCard(
    title: String,
    subtitle: String,
    min: Long,
    max: Long,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val borderColor = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatNairaRange(min, max),
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun rememberDecodedBitmap(base64: String?) =
    remember(base64) { decodeBase64ToBitmap(base64) }

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StatusPill(status: String) {
    val (bg, fg, label) = when (status.lowercase()) {
        "approved" -> Triple(TrendRisingSoft, TrendRising, "Approved")
        "rejected" -> Triple(TrendFallingSoft, TrendFalling, "Rejected")
        "suspended" -> Triple(Color(0xFFFEF3C7), Color(0xFFB45309), "Suspended")
        "resolved" -> Triple(TrendRisingSoft, TrendRising, "Resolved")
        "dismissed" -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Dismissed")
        "open" -> Triple(TrendFallingSoft, TrendFalling, "Open")
        "sold" -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Sold")
        else -> Triple(TrendStableSoft, TrendStable, "Pending")
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text = label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
