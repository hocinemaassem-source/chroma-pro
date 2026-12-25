package com.chromapro.studio.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.GradingSource
import com.chromapro.studio.model.HistogramStats
import com.chromapro.studio.model.VideoAnalysisResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HybridGradeResult(
    val params: ColorGradingParams,
    val source: GradingSource,
    val fallbackReason: String? = null
)

/**
 * Coordinates the Hybrid AI Brain for both Video Color Grading and Photo Auto-Tune:
 * 1. Online + API key present -> Google AI Studio (Header Auth) with editable model
 * 2. Offline / missing API key / forceOffline / API error -> Local Offline Histogram Auto-Enhancement
 */
class HybridColoristEngine(
    private val context: Context,
    private val geminiClient: GeminiColoristClient = GeminiColoristClient()
) {

    suspend fun grade(
        analysis: VideoAnalysisResult,
        apiKey: String?,
        isArabic: Boolean,
        modelId: String = GeminiColoristClient.DEFAULT_MODEL_ID,
        forceOffline: Boolean = false
    ): HybridGradeResult = withContext(Dispatchers.IO) {
        if (forceOffline) {
            return@withContext runOffline(analysis.histogramStats, analysis.metadata.isHdr, isArabic, null)
        }

        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) {
            val reason = if (isArabic) "لم يتم إدخال مفتاح Gemini API" else "No Gemini API key configured"
            return@withContext runOffline(analysis.histogramStats, analysis.metadata.isHdr, isArabic, reason)
        }

        if (!isNetworkAvailable()) {
            val reason = if (isArabic) "الجهاز غير متصل بالإنترنت" else "Device is offline"
            return@withContext runOffline(analysis.histogramStats, analysis.metadata.isHdr, isArabic, reason)
        }

        if (analysis.keyframes.isEmpty()) {
            val reason = if (isArabic) "تعذر استخراج إطارات للمعاينة" else "No keyframes extracted"
            return@withContext runOffline(analysis.histogramStats, analysis.metadata.isHdr, isArabic, reason)
        }

        return@withContext try {
            val geminiParams = geminiClient.requestColorGrade(
                apiKey = key,
                analysis = analysis,
                isArabic = isArabic,
                modelId = modelId
            )
            HybridGradeResult(
                params = geminiParams,
                source = GradingSource.GEMINI_AI,
                fallbackReason = null
            )
        } catch (t: Throwable) {
            val briefError = t.message?.take(90) ?: t.javaClass.simpleName
            runOffline(analysis.histogramStats, analysis.metadata.isHdr, isArabic, briefError)
        }
    }

    suspend fun autoTunePhoto(
        thumbnailJpeg: ByteArray,
        width: Int,
        height: Int,
        stats: HistogramStats,
        apiKey: String?,
        isArabic: Boolean,
        modelId: String = GeminiColoristClient.DEFAULT_MODEL_ID,
        forceOffline: Boolean = false
    ): HybridGradeResult = withContext(Dispatchers.IO) {
        if (forceOffline) {
            return@withContext runOffline(stats, false, isArabic, null)
        }

        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) {
            val reason = if (isArabic) "لم يتم إدخال مفتاح Gemini API" else "No Gemini API key configured"
            return@withContext runOffline(stats, false, isArabic, reason)
        }

        if (!isNetworkAvailable()) {
            val reason = if (isArabic) "الجهاز غير متصل بالإنترنت" else "Device is offline"
            return@withContext runOffline(stats, false, isArabic, reason)
        }

        return@withContext try {
            val geminiParams = geminiClient.requestPhotoAutoTune(
                apiKey = key,
                thumbnailJpeg = thumbnailJpeg,
                width = width,
                height = height,
                stats = stats,
                isArabic = isArabic,
                modelId = modelId
            )
            HybridGradeResult(
                params = geminiParams,
                source = GradingSource.GEMINI_AI,
                fallbackReason = null
            )
        } catch (t: Throwable) {
            val briefError = t.message?.take(90) ?: t.javaClass.simpleName
            runOffline(stats, false, isArabic, briefError)
        }
    }

    private fun runOffline(
        stats: HistogramStats,
        isHdr: Boolean,
        isArabic: Boolean,
        fallbackReason: String?
    ): HybridGradeResult {
        val localParams = OfflineHistogramAnalyzer.computeAutoGrade(
            stats = stats,
            isHdr = isHdr,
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
