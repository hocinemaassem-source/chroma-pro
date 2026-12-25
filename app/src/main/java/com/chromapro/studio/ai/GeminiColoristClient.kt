package com.chromapro.studio.ai

import android.util.Base64
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.HistogramStats
import com.chromapro.studio.model.VideoAnalysisResult
import com.chromapro.studio.security.ApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Google AI Studio Gemini Client (default model `gemini-3.5-flash-lite`, editable in Settings)
 * using `x-goog-api-key` HTTP header authentication for ALL keys (`AQ.` and `AIza...`).
 *
 * - Never appends `?key=` to URLs
 * - Never routes to Vertex AI
 * - Supports both Video Keyframe Color Grading and Photo Auto-Tune on tiny thumbnails (<100 KB)
 */
class GeminiColoristClient(
    private val service: GeminiApiService = createDefaultService()
) {

    suspend fun requestColorGrade(
        apiKey: String,
        analysis: VideoAnalysisResult,
        isArabic: Boolean,
        modelId: String = DEFAULT_MODEL_ID
    ): ColorGradingParams = withContext(Dispatchers.IO) {
        val cleanKey = ApiKeyStore.cleanKeyInput(apiKey)
        require(cleanKey.isNotEmpty()) { "Google AI Studio API key is empty" }
        val resolvedModel = sanitizeModelId(modelId)

        val parts = mutableListOf<GeminiPart>()
        parts += GeminiPart(text = buildMetadataPrompt(analysis, isArabic))

        for (frame in analysis.keyframes.take(3)) {
            val encoded = Base64.encodeToString(frame.jpegBytes, Base64.NO_WRAP)
            parts += GeminiPart(
                inlineData = GeminiInlineData(
                    mimeType = "image/jpeg",
                    data = encoded
                )
            )
        }

        val request = GeminiGenerateContentRequest(
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = buildSystemInstruction(isArabic)))
            ),
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = parts
                )
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.2f,
                responseMimeType = "application/json",
                responseSchema = buildGradingResponseSchema()
            )
        )

        executeGradingCall(resolvedModel, cleanKey, request)
    }

    /**
     * AI Photo Auto-Tune: sends ONLY a tiny compressed thumbnail (< 80 KB) + local histogram stats
     * to Google AI Studio via `x-goog-api-key` header and returns structured photo sliders.
     */
    suspend fun requestPhotoAutoTune(
        apiKey: String,
        thumbnailJpeg: ByteArray,
        width: Int,
        height: Int,
        stats: HistogramStats,
        isArabic: Boolean,
        modelId: String = DEFAULT_MODEL_ID
    ): ColorGradingParams = withContext(Dispatchers.IO) {
        val cleanKey = ApiKeyStore.cleanKeyInput(apiKey)
        require(cleanKey.isNotEmpty()) { "Google AI Studio API key is empty" }
        val resolvedModel = sanitizeModelId(modelId)

        val encoded = Base64.encodeToString(thumbnailJpeg, Base64.NO_WRAP)
        val lang = if (isArabic) "Arabic" else "English"
        val prompt = """
Photo Technical Metadata:
- Dimensions: ${width}x${height}
- Mean Luma: ${"%.3f".format(java.util.Locale.US, stats.meanLuma)} (P05=${"%.2f".format(java.util.Locale.US, stats.lumaP05)}, P95=${"%.2f".format(java.util.Locale.US, stats.lumaP95)})
- Shadow Clipped: ${"%.1f".format(java.util.Locale.US, stats.shadowClipFraction * 100f)}% | Highlight Clipped: ${"%.1f".format(java.util.Locale.US, stats.highlightClipFraction * 100f)}%
- Mean RGB: R=${"%.2f".format(java.util.Locale.US, stats.meanRed)}, G=${"%.2f".format(java.util.Locale.US, stats.meanGreen)}, B=${"%.2f".format(java.util.Locale.US, stats.meanBlue)}
- Mean Saturation: ${"%.2f".format(java.util.Locale.US, stats.meanSaturation)} | Skin Fraction: ${"%.1f".format(java.util.Locale.US, stats.skinPixelFraction * 100f)}%
- Requested Reasoning Language: $lang

Auto-tune this photograph for maximum perceptual clarity, natural skin tones, and balanced contrast before compression. Return ONLY valid JSON.
        """.trimIndent()

        val request = GeminiGenerateContentRequest(
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = buildSystemInstruction(isArabic)))
            ),
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(
                        GeminiPart(text = prompt),
                        GeminiPart(
                            inlineData = GeminiInlineData(
                                mimeType = "image/jpeg",
                                data = encoded
                            )
                        )
                    )
                )
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.2f,
                responseMimeType = "application/json",
                responseSchema = buildGradingResponseSchema()
            )
        )

        executeGradingCall(resolvedModel, cleanKey, request)
    }

    private suspend fun executeGradingCall(
        resolvedModel: String,
        cleanKey: String,
        request: GeminiGenerateContentRequest
    ): ColorGradingParams {
        val httpResponse = service.generateContent(
            model = resolvedModel,
            apiKey = cleanKey,
            request = request
        )
        if (!httpResponse.isSuccessful) {
            val errDetail = extractErrorMessage(runCatching { httpResponse.errorBody()?.string() }.getOrNull())
            throw IllegalStateException("HTTP ${httpResponse.code()}: ${errDetail ?: httpResponse.message()}")
        }

        val body = httpResponse.body()
            ?: throw IllegalStateException("Empty response body from Google AI Studio")

        if (body.error != null) {
            throw IllegalStateException("API error ${body.error.code ?: ""}: ${body.error.message ?: body.error.status}")
        }

        val rawJsonText = body.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.firstOrNull { !it.text.isNullOrBlank() }
            ?.text
            ?: throw IllegalStateException("No structured JSON candidate returned")

        return parseGradingJson(rawJsonText)
    }

    /**
     * Tests any Google AI Studio key (`AQ.` or `AIza...`) via `x-goog-api-key` header
     * against the configured model (default: gemini-3.5-flash-lite).
     */
    suspend fun testApiKey(
        apiKey: String,
        modelId: String = DEFAULT_MODEL_ID
    ): ApiKeyTestResult = withContext(Dispatchers.IO) {
        val cleanKey = ApiKeyStore.cleanKeyInput(apiKey)
        val resolvedModel = sanitizeModelId(modelId)
        if (cleanKey.isEmpty()) {
            return@withContext ApiKeyTestResult(
                success = false,
                httpCode = null,
                endpointLabel = ENDPOINT_LABEL,
                message = "API key is empty"
            )
        }

        try {
            val response = service.generateContent(
                model = resolvedModel,
                apiKey = cleanKey,
                request = GeminiGenerateContentRequest(
                    contents = listOf(
                        GeminiContent(
                            role = "user",
                            parts = listOf(GeminiPart(text = "Reply with OK."))
                        )
                    ),
                    generationConfig = GeminiGenerationConfig(
                        temperature = 0.0f,
                        maxOutputTokens = 8
                    )
                )
            )
            val code = response.code()
            if (response.isSuccessful) {
                val reply = response.body()
                    ?.candidates?.firstOrNull()
                    ?.content?.parts?.firstOrNull()?.text
                    ?.trim()
                    ?.take(40)
                    .orEmpty()
                ApiKeyTestResult(
                    success = true,
                    httpCode = code,
                    endpointLabel = ENDPOINT_LABEL,
                    message = if (reply.isNotEmpty()) {
                        "HTTP $code OK ($resolvedModel: $reply)"
                    } else {
                        "HTTP $code OK ($resolvedModel)"
                    }
                )
            } else {
                val err = extractErrorMessage(runCatching { response.errorBody()?.string() }.getOrNull())
                    ?: response.message().ifBlank { "Request rejected" }
                ApiKeyTestResult(
                    success = false,
                    httpCode = code,
                    endpointLabel = ENDPOINT_LABEL,
                    message = "HTTP $code ($resolvedModel): $err"
                )
            }
        } catch (t: Throwable) {
            ApiKeyTestResult(
                success = false,
                httpCode = null,
                endpointLabel = ENDPOINT_LABEL,
                message = t.localizedMessage ?: t.javaClass.simpleName
            )
        }
    }

    companion object {
        const val DEFAULT_MODEL_ID = "gemini-3.5-flash-lite"
        const val AI_STUDIO_BASE_URL = "https://generativelanguage.googleapis.com/"
        const val ENDPOINT_LABEL = "Google AI Studio (Header Auth)"

        fun sanitizeModelId(raw: String?): String {
            val cleaned = raw?.trim()
                ?.removePrefix("models/")
                ?.replace(Regex("[^a-zA-Z0-9._-]"), "")
                .orEmpty()
            return cleaned.ifEmpty { DEFAULT_MODEL_ID }
        }

        fun buildEndpointUrl(modelId: String = DEFAULT_MODEL_ID): String {
            return "${AI_STUDIO_BASE_URL}v1beta/models/${sanitizeModelId(modelId)}:generateContent"
        }

        val json: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }

        fun detectEndpointLabel(@Suppress("UNUSED_PARAMETER") apiKey: String): String = ENDPOINT_LABEL

        fun extractErrorMessage(rawErrorBody: String?): String? {
            if (rawErrorBody.isNullOrBlank()) return null
            val parsed = runCatching {
                json.decodeFromString<GeminiGenerateContentResponse>(rawErrorBody).error?.message
            }.getOrNull()
            return (parsed ?: rawErrorBody.trim()).take(220)
        }

        fun createDefaultService(): GeminiApiService {
            val okHttpClient = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(AI_STUDIO_BASE_URL)
                .client(okHttpClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(GeminiApiService::class.java)
        }

        fun buildGradingResponseSchema(): JsonObject = buildJsonObject {
            put("type", "OBJECT")
            put(
                "properties",
                buildJsonObject {
                    put("exposure", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "EV stops adjustment between -2.0 and +2.0 (0.0 neutral)")
                    })
                    put("contrast", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "Contrast multiplier between 0.5 and 1.6 (1.0 neutral)")
                    })
                    put("saturation", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "Saturation multiplier between 0.0 and 2.0 (1.0 neutral)")
                    })
                    put("vibrance", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "Selective vibrance between -1.0 and +1.0 (0.0 neutral)")
                    })
                    put("warmth", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "White balance warmth between -1.0 cool and +1.0 warm (0.0 neutral)")
                    })
                    put("highlights", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "Highlights recovery between -1.0 and +1.0 (0.0 neutral)")
                    })
                    put("shadows", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "Shadows lift between -1.0 and +1.0 (0.0 neutral)")
                    })
                    put("sharpness", buildJsonObject {
                        put("type", "NUMBER")
                        put("description", "Micro-contrast sharpness between 0.0 and 1.0 (0.0 neutral)")
                    })
                    put("skinToneProtect", buildJsonObject {
                        put("type", "BOOLEAN")
                        put("description", "Enable skin-tone saturation guard")
                    })
                    put("reasoning", buildJsonObject {
                        put("type", "STRING")
                        put("description", "Concise 1-2 sentence explanation in the user's language")
                    })
                }
            )
            put(
                "required",
                buildJsonArray {
                    add("exposure")
                    add("contrast")
                    add("saturation")
                    add("vibrance")
                    add("warmth")
                    add("highlights")
                    add("shadows")
                    add("sharpness")
                    add("skinToneProtect")
                    add("reasoning")
                }
            )
        }

        fun buildSystemInstruction(isArabic: Boolean): String {
            val langDirective = if (isArabic) {
                "Write the 'reasoning' field in clear, natural Arabic (العربية)."
            } else {
                "Write the 'reasoning' field in clear, concise English."
            }
            return """
You are a Senior DaVinci Resolve Colorist & Photo Retoucher inside H converter, a native mobile optimization studio.
Analyze the provided downscaled frames/photo and technical metadata and return ONLY a JSON object matching the schema.

Strict Grading Rules:
1. Protect human skin tones: ALWAYS set skinToneProtect=true when faces/skin appear, and avoid heavy saturation or orange shifts.
2. Avoid oversaturation or crushed blacks: keep contrast usually within 0.90..1.25 and saturation within 0.85..1.22 unless footage is severely log/flat.
3. HDR-to-SDR safety: when isHdr=true or highlights clipping > 5%, pull highlights negative (-0.15 to -0.45) and avoid pushing exposure high.
4. Keep sharpness tasteful (0.05..0.30); use <= 0.10 on noisy low-light scenes.
5. $langDirective
            """.trimIndent()
        }

        fun buildMetadataPrompt(analysis: VideoAnalysisResult, isArabic: Boolean): String {
            val m = analysis.metadata
            val h = analysis.histogramStats
            val lang = if (isArabic) "Arabic" else "English"
            return """
Technical Video Metadata:
- Resolution: ${m.displayWidth}x${m.displayHeight} @ ${"%.1f".format(java.util.Locale.US, m.frameRate)} fps
- Color Pipeline: ${m.colorTransferName} (isHdr=${m.isHdr})
- Average Luma: ${"%.3f".format(java.util.Locale.US, m.averageLuma)} (P05=${"%.2f".format(java.util.Locale.US, h.lumaP05)}, P50=${"%.2f".format(java.util.Locale.US, h.lumaP50)}, P95=${"%.2f".format(java.util.Locale.US, h.lumaP95)})
- Shadow Clipped: ${"%.1f".format(java.util.Locale.US, m.shadowClippedFraction * 100f)}%
- Highlight Clipped: ${"%.1f".format(java.util.Locale.US, m.highlightClippedFraction * 100f)}%
- Mean RGB Balance: R=${"%.2f".format(java.util.Locale.US, h.meanRed)}, G=${"%.2f".format(java.util.Locale.US, h.meanGreen)}, B=${"%.2f".format(java.util.Locale.US, h.meanBlue)}
- Mean Saturation: ${"%.2f".format(java.util.Locale.US, h.meanSaturation)} | Skin Fraction: ${"%.1f".format(java.util.Locale.US, h.skinPixelFraction * 100f)}%
- Requested Reasoning Language: $lang

Grade these ${analysis.keyframes.size} keyframes with cinematic balance and return ONLY valid JSON.
            """.trimIndent()
        }

        fun parseGradingJson(rawText: String): ColorGradingParams {
            val cleaned = rawText
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val jsonSlice = if (start >= 0 && end > start) {
                cleaned.substring(start, end + 1)
            } else {
                cleaned
            }
            return json.decodeFromString<ColorGradingParams>(jsonSlice).sanitized()
        }
    }
}
