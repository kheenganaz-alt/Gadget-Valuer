package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ComparisonMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val TAG = "GadgetAiService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

@Serializable
data class GadgetValuationResult(
    val name: String,
    val brand: String,
    val model: String,
    val category: String,
    val estimatedSpecs: String,
    val confidenceScore: Int,
    val ukUsedMin: Long,
    val ukUsedMax: Long,
    val fairlyUsedMin: Long,
    val fairlyUsedMax: Long,
    val marketTrend: String, // "rising", "stable", "falling"
    val conditionFactors: List<String>,
    val commonIssues: List<String>,
    val resaleAdvice: String,
    val similarAlternatives: List<String>,
    val localMarketAnalysis: String,
    val screenVerificationTips: String,
    val batteryInspectionTips: String,
    val lockVerificationTips: String,
    val standardRepairsWarning: String
)

@Serializable
data class ComparisonMetricRow(
    val label: String,
    val gadgetAValue: String,
    val gadgetBValue: String
)

@Serializable
data class GadgetComparisonResult(
    val gadgetAName: String,
    val gadgetBName: String,
    val mode: String, // "price_usage" or "benchmark"
    val gadgetAUkMin: Long,
    val gadgetAUkMax: Long,
    val gadgetAFairlyMin: Long,
    val gadgetAFairlyMax: Long,
    val gadgetBUkMin: Long,
    val gadgetBUkMax: Long,
    val gadgetBFairlyMin: Long,
    val gadgetBFairlyMax: Long,
    val summary: String,
    val verdict: String,
    val rows: List<ComparisonMetricRow>
)

class GadgetAiService {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val valuationSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Full recognizable gadget name including key variant/storage if visible"),
            "brand" to Schema.string(description = "Manufacturer brand, e.g. Apple, Samsung, HP, Dell"),
            "model" to Schema.string(description = "Exact model name"),
            "category" to Schema.enumeration(listOf("Phone", "Laptop", "Tablet", "Smartwatch", "Other")),
            "estimatedSpecs" to Schema.string(description = "Concise summary of key specs (storage, RAM, chipset, display)"),
            "confidenceScore" to Schema.integer(description = "Identification confidence score from 0 to 100"),
            "ukUsedMin" to Schema.integer(description = "Realistic minimum UK Used price in Nigerian Naira (NGN integer)"),
            "ukUsedMax" to Schema.integer(description = "Realistic maximum UK Used price in Nigerian Naira (NGN integer)"),
            "fairlyUsedMin" to Schema.integer(description = "Realistic minimum locally Fairly Used price in Nigerian Naira (NGN integer)"),
            "fairlyUsedMax" to Schema.integer(description = "Realistic maximum locally Fairly Used price in Nigerian Naira (NGN integer)"),
            "marketTrend" to Schema.enumeration(listOf("rising", "stable", "falling")),
            "conditionFactors" to Schema.array(
                items = Schema.string(),
                description = "4-6 specific condition factors that affect this gadget's Nigerian resale price"
            ),
            "commonIssues" to Schema.array(
                items = Schema.string(),
                description = "3-5 common hardware or software faults buyers should check"
            ),
            "resaleAdvice" to Schema.string(description = "Practical best resale advice for Nigerian buyers and sellers"),
            "similarAlternatives" to Schema.array(
                items = Schema.string(),
                description = "3-4 comparable gadget alternatives in a similar NGN price bracket"
            ),
            "localMarketAnalysis" to Schema.string(description = "Short market demand breakdown across Nigerian gadget hubs"),
            "screenVerificationTips" to Schema.string(description = "How to inspect the display/screen for this model"),
            "batteryInspectionTips" to Schema.string(description = "How to check battery health/cycle count"),
            "lockVerificationTips" to Schema.string(description = "How to verify iCloud, Google FRP, MDM, or BIOS lock is clear"),
            "standardRepairsWarning" to Schema.string(description = "Key repair risks and replacement part warnings")
        )
    )

    private val comparisonSchema = Schema.obj(
        properties = mapOf(
            "gadgetAName" to Schema.string(),
            "gadgetBName" to Schema.string(),
            "mode" to Schema.enumeration(listOf("price_usage", "benchmark")),
            "gadgetAUkMin" to Schema.integer(description = "UK Used min NGN price for gadget A"),
            "gadgetAUkMax" to Schema.integer(description = "UK Used max NGN price for gadget A"),
            "gadgetAFairlyMin" to Schema.integer(description = "Fairly Used min NGN price for gadget A"),
            "gadgetAFairlyMax" to Schema.integer(description = "Fairly Used max NGN price for gadget A"),
            "gadgetBUkMin" to Schema.integer(description = "UK Used min NGN price for gadget B"),
            "gadgetBUkMax" to Schema.integer(description = "UK Used max NGN price for gadget B"),
            "gadgetBFairlyMin" to Schema.integer(description = "Fairly Used min NGN price for gadget B"),
            "gadgetBFairlyMax" to Schema.integer(description = "Fairly Used max NGN price for gadget B"),
            "summary" to Schema.string(description = "Concise Nigerian market overview comparing both gadgets"),
            "verdict" to Schema.string(description = "Clear final recommendation or overall benchmark verdict"),
            "rows" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(),
                        "gadgetAValue" to Schema.string(),
                        "gadgetBValue" to Schema.string()
                    )
                ),
                description = "Exact comparison metrics requested by the chosen mode"
            )
        )
    )

    private val valuationSystemPrompt = content("system") {
        text(
            """
            You are Gadget Valuer NG, an expert Nigerian gadget appraiser and hardware inspector for buyers, sellers, and everyday users (not just swappers).
            Identify the exact gadget from the photo and/or hint text carefully — NEVER default to iPhone 13 when another device is shown or described.
            Estimate realistic current Nigerian secondary-market prices in Nigerian Naira (NGN) for:
            1. UK Used (foreign-used Grade A/B clean unit)
            2. Fairly Used (locally used in Nigeria, normal wear)
            Return valid JSON strictly matching the schema. Lower confidenceScore honestly if the photo is blurry or ambiguous.
            """.trimIndent()
        )
    }

    private val comparisonSystemPrompt = content("system") {
        text(
            """
            You are Gadget Valuer NG, an expert Nigerian electronics analyst comparing two gadgets for buyers, sellers, students, and businesses.
            Estimate realistic Nigerian Naira (NGN) UK Used and Fairly Used price ranges for both devices.
            Strictly return the exact rows required by the selected comparison mode.
            """.trimIndent()
        )
    }

    private fun createValuationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = valuationSchema
                maxOutputTokens = 4096
                temperature = 0.2f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = valuationSystemPrompt
        )

    private fun createComparisonModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = comparisonSchema
                maxOutputTokens = 4096
                temperature = 0.2f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = comparisonSystemPrompt
        )

    private val primaryValuationModel by lazy {
        createValuationModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }
    private val fallbackValuationModel by lazy {
        createValuationModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }
    private val primaryComparisonModel by lazy {
        createComparisonModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }
    private val fallbackComparisonModel by lazy {
        createComparisonModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeGadget(
        hintText: String,
        categoryHint: String,
        bitmap: Bitmap?
    ): GadgetValuationResult {
        val safeBitmap = bitmap?.let { scaleForAi(it, 1024) }
        val prompt = content {
            if (safeBitmap != null) {
                image(safeBitmap)
                text(
                    buildString {
                        append("Identify this exact gadget from the photo and estimate its current Nigerian market value in NGN.")
                        if (categoryHint.isNotBlank() && categoryHint != "Auto") {
                            append(" Category hint: $categoryHint.")
                        }
                        if (hintText.isNotBlank()) {
                            append(" User hint/model note: $hintText.")
                        } else {
                            append(" Do not assume iPhone if the photo shows another brand or category.")
                        }
                    }
                )
            } else {
                text(
                    "Provide a detailed Nigerian market valuation in NGN for: \"$hintText\" (category hint: $categoryHint)."
                )
            }
        }

        val jsonText = runWithFallback(primaryValuationModel, fallbackValuationModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty valuation response. Please try again.")
        }

        val parsed = jsonParser.decodeFromString<GadgetValuationResult>(jsonText)
        return parsed.copy(
            confidenceScore = parsed.confidenceScore.coerceIn(0, 100),
            ukUsedMax = maxOf(parsed.ukUsedMin, parsed.ukUsedMax),
            fairlyUsedMax = maxOf(parsed.fairlyUsedMin, parsed.fairlyUsedMax),
            marketTrend = parsed.marketTrend.lowercase().takeIf { it in listOf("rising", "stable", "falling") } ?: "stable"
        )
    }

    suspend fun compareGadgets(
        deviceA: String,
        deviceB: String,
        mode: ComparisonMode
    ): GadgetComparisonResult {
        val modePrompt = when (mode) {
            ComparisonMode.PRICE_USAGE -> """
                Mode: price_usage ("Price & Usage Comparison").
                Include rows with these exact labels in order:
                1. "UK Used Price (NGN)"
                2. "Fairly Used Price (NGN)"
                3. "Best Value Choice"
                4. "Best for Student Use"
                5. "Best for Business Use"
                6. "Best for Gaming"
                7. "Best for Content Creation"
                8. "Expected Durability"
                9. "Common Repair Risks"
                Put the final recommendation inside "verdict".
            """.trimIndent()
            ComparisonMode.BENCHMARK -> """
                Mode: benchmark ("Benchmark Comparison").
                Include rows with these exact labels in order:
                1. "Performance Level"
                2. "Release Year"
                3. "Chipset / Processor"
                4. "RAM & Storage"
                5. "Camera Quality"
                6. "Battery Strength"
                7. "Market Demand (NG)"
                8. "Resale Speed"
                Put the overall benchmark verdict inside "verdict".
            """.trimIndent()
        }

        val prompt = content {
            text(
                """
                Compare these two gadgets for the Nigerian market:
                Gadget A: "$deviceA"
                Gadget B: "$deviceB"

                $modePrompt
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryComparisonModel, fallbackComparisonModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty comparison response. Please try again.")
        }

        val parsed = jsonParser.decodeFromString<GadgetComparisonResult>(jsonText)
        return parsed.copy(
            mode = mode.key,
            gadgetAUkMax = maxOf(parsed.gadgetAUkMin, parsed.gadgetAUkMax),
            gadgetAFairlyMax = maxOf(parsed.gadgetAFairlyMin, parsed.gadgetAFairlyMax),
            gadgetBUkMax = maxOf(parsed.gadgetBUkMin, parsed.gadgetBUkMax),
            gadgetBFairlyMax = maxOf(parsed.gadgetBFairlyMin, parsed.gadgetBFairlyMax)
        )
    }

    private fun scaleForAi(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = w.toFloat() / h.toFloat()
        val targetW = if (w > h) maxDim else (maxDim * ratio).toInt().coerceAtLeast(1)
        val targetH = if (w > h) (maxDim / ratio).toInt().coerceAtLeast(1) else maxDim
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
