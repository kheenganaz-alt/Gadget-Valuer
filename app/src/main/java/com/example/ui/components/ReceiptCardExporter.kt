package com.example.ui.components

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.io.FileOutputStream

private const val ALERTS_CHANNEL_ID = "gadget_valuer_alerts"

/**
 * Generates a crisp branded PNG valuation receipt card and opens the Android share sheet
 * (compatible with WhatsApp, Telegram, Email, etc.) via FileProvider.
 */
fun exportValuationCardImage(
    context: Context,
    deviceName: String,
    brand: String,
    category: String,
    confidenceScore: Int,
    marketTrend: String,
    ukMin: Long,
    ukMax: Long,
    fairlyMin: Long,
    fairlyMax: Long,
    adjustedLabel: String? = null,
    adjustedMin: Long? = null,
    adjustedMax: Long? = null
) {
    val width = 1080
    val height = if (adjustedMin != null && adjustedMax != null) 1280 else 1100
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Soft light canvas background
    canvas.drawColor(Color.parseColor("#F6F5FA"))

    // Header gradient banner
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), 320f,
            Color.parseColor("#4C1D95"),
            Color.parseColor("#6D28D9"),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), 320f, headerPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 46f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("Gadget Valuer NG", 64f, 110f, titlePaint)

    val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EDE9FE")
        textSize = 28f
    }
    canvas.drawText("Official Market Valuation Report • NGN", 64f, 160f, subHeaderPaint)

    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 255, 255, 255)
    }
    canvas.drawRoundRect(RectF(64f, 195f, 430f, 255f), 30f, 30f, badgePaint)
    val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("${confidenceScore.coerceIn(0, 100)}% Match • ${marketTrend.replaceFirstChar { it.uppercase() }}", 92f, 234f, badgeTextPaint)

    // Main white card
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(20f, 0f, 8f, Color.argb(24, 0, 0, 0))
    }
    canvas.drawRoundRect(RectF(48f, 290f, width - 48f, height - 96f), 36f, 36f, cardPaint)

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6D28D9")
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("$brand • $category".uppercase(), 92f, 376f, labelPaint)

    val devicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#11131A")
        textSize = 48f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val clippedName = if (deviceName.length > 34) deviceName.take(33) + "…" else deviceName
    canvas.drawText(clippedName, 92f, 444f, devicePaint)

    var y = 515f
    y = drawPriceBlock(
        canvas = canvas,
        yTop = y,
        width = width,
        title = "UK USED PRICE RANGE (NGN)",
        range = formatNairaRange(ukMin, ukMax),
        subtitle = "Foreign-used Grade A/B clean condition",
        highlight = true
    )
    y += 28f
    y = drawPriceBlock(
        canvas = canvas,
        yTop = y,
        width = width,
        title = "FAIRLY USED PRICE RANGE (NGN)",
        range = formatNairaRange(fairlyMin, fairlyMax),
        subtitle = "Locally used in Nigeria, normal wear",
        highlight = false
    )
    if (adjustedMin != null && adjustedMax != null && !adjustedLabel.isNullOrBlank()) {
        y += 28f
        drawPriceBlock(
            canvas = canvas,
            yTop = y,
            width = width,
            title = "ADJUSTED (${adjustedLabel.uppercase()})",
            range = formatNairaRange(adjustedMin, adjustedMax),
            subtitle = "Tailored to checked condition & accessories",
            highlight = false
        )
    }

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(
        "Generated via Gadget Valuer NG • Realistic market estimates, verify physically before payment.",
        width / 2f,
        height - 38f,
        footerPaint
    )

    val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
    val outFile = File(dir, "valuation_${System.currentTimeMillis()}.png")
    FileOutputStream(outFile).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "Gadget Valuer NG Report: $deviceName — UK Used: ${formatNairaRange(ukMin, ukMax)}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Valuation Receipt Card"))
}

private fun drawPriceBlock(
    canvas: Canvas,
    yTop: Float,
    width: Int,
    title: String,
    range: String,
    subtitle: String,
    highlight: Boolean
): Float {
    val boxHeight = 165f
    val rect = RectF(92f, yTop, width - 92f, yTop + boxHeight)
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (highlight) Color.parseColor("#EDE9FE") else Color.parseColor("#F3F4F6")
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (highlight) 3f else 2f
        color = if (highlight) Color.parseColor("#6D28D9") else Color.parseColor("#D1D5DB")
    }
    canvas.drawRoundRect(rect, 24f, 24f, fillPaint)
    canvas.drawRoundRect(rect, 24f, 24f, borderPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (highlight) Color.parseColor("#5B21B6") else Color.parseColor("#4B5563")
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val rangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#11131A")
        textSize = 42f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textSize = 22f
    }

    canvas.drawText(title, 128f, yTop + 48f, titlePaint)
    canvas.drawText(range, 128f, yTop + 106f, rangePaint)
    canvas.drawText(subtitle, 128f, yTop + 142f, subPaint)
    return yTop + boxHeight
}

/**
 * Ensures the notification channel exists and shows a local Android notification
 * when cloud alerts arrive and the user has opted into alerts.
 */
fun postLocalAlertNotification(context: Context, title: String, message: String, notificationId: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            ALERTS_CHANNEL_ID,
            "Gadget Valuer Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Updates on shop approvals, spotlight listings, and moderation notes"
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
    }
    val builder = NotificationCompat.Builder(context, ALERTS_CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)

    runCatching {
        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }
}

/** Escapes a single CSV field per RFC 4180. */
fun csvEscape(value: String): String {
    val clean = value.replace("\r", " ").replace("\n", " ")
    return if (clean.contains(',') || clean.contains('"')) {
        "\"${clean.replace("\"", "\"\"")}\""
    } else clean
}

/** Writes CSV content into cache/shared_cards and opens the Android share sheet via FileProvider. */
fun exportCsvReport(
    context: Context,
    filename: String,
    csvContent: String,
    chooserTitle: String = "Export CSV Report"
) {
    val safeName = filename.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "export.csv" }
    val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
    val outFile = File(dir, safeName)
    outFile.writeText(csvContent, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, safeName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}
