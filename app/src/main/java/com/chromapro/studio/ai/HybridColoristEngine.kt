package com.chromapro.studio.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.GradingSource
import com.chromapro.studio.model.VideoAnalysisResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HybridGradeResult(
    val params: ColorGradingParams,
    val source: GradingSource,
    val fallbackReason: String? = null
)

/**
 * Coordinates the Hybrid AI Brain:
 * 1. When online + API key present + keyframes available -> Gemini 2.5 Flash Structured JSON
 * 2. When offline, missing API key, forceOffline=true, or API error -> Offline Histogram Auto-Enhancement
 */
class HybridColoristEngine(
    private val context: Context,
    private val geminiClient: GeminiColoristClient = GeminiColoristClient()
) {

    suspend fun grade(
        analysis: VideoAnalysisResult,
        apiKey: String?,
        isArabic: Boolean,
        forceOffline: Boolean = false
    ): HybridGradeResult = withContext(Dispatchers.IO) {
        if (forceOffline) {
            return@withContext runOffline(analysis, isArabic, fallbackReason = null)
        }

        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) {
            val reason = if (isArabic) {
                "لم يتم إدخال مفتاح Gemini API"
            } else {
                "No Gemini API key configured"
            }
            return@withContext runOffline(analysis, isArabic, fallbackReason = reason)
        }

        if (!isNetworkAvailable()) {
            val reason = if (isArabic) {
                "الجهاز غير متصل بالإنترنت"
            } else {
                "Device is offline"
            }
            return@withContext runOffline(analysis, isArabic, fallbackReason = reason)
        }

        if (analysis.keyframes.isEmpty()) {
            val reason = if (isArabic) {
                "تعذر استخراج إطارات للمعاينة"
            } else {
                "No keyframes extracted"
            }
            return@withContext runOffline(analysis, isArabic, fallbackReason = reason)
        }

        return@withContext try {
            val geminiParams = geminiClient.requestColorGrade(
                apiKey = key,
                analysis = analysis,
                isArabic = isArabic
            )
            HybridGradeResult(
                params = geminiParams,
                source = GradingSource.GEMINI_AI,
                fallbackReason = null
            )
        } catch (t: Throwable) {
            val briefError = t.message?.take(90) ?: t.javaClass.simpleName
            runOffline(analysis, isArabic, fallbackReason = briefError)
        }
    }

    private fun runOffline(
        analysis: VideoAnalysisResult,
        isArabic: Boolean,
        fallbackReason: String?
    ): HybridGradeResult {
        val localParams = OfflineHistogramAnalyzer.computeAutoGrade(
            stats = analysis.histogramStats,
            isHdr = analysis.metadata.isHdr,
            isArabic = isArabic
        )
        return HybridGradeResult(
            params = localParams,
            source = GradingSource.OFFLINE_HISTOGRAM,
            fallbackReason = fallbackReason
        )
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
