package com.chromapro.studio.ai

import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.HistogramStats
import kotlin.math.ln
import kotlin.math.round

/**
 * Pure-Kotlin Offline Histogram Auto-Enhancement Engine.
 *
 * Used automatically whenever:
 * - The device has no internet connection
 * - No Gemini API key is configured
 * - The Gemini API call fails or times out
 * - The user explicitly triggers "Offline Auto"
 */
object OfflineHistogramAnalyzer {

    /**
     * Computes HistogramStats from raw ARGB_8888 pixel buffers (e.g. from scaled keyframes).
     */
    fun computeStatsFromArgb(
        framesArgb: List<IntArray>,
        stride: Int = 2
    ): HistogramStats {
        val histogram = IntArray(256)
        var totalSamples = 0L
        var sumLuma = 0.0
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumSat = 0.0
        var shadowClipped = 0L
        var highlightClipped = 0L
        var skinPixels = 0L

        val step = stride.coerceAtLeast(1)

        for (pixels in framesArgb) {
            var i = 0
            while (i < pixels.size) {
                val argb = pixels[i]
                val r = ((argb ushr 16) and 0xFF) / 255.0
                val g = ((argb ushr 8) and 0xFF) / 255.0
                val b = (argb and 0xFF) / 255.0

                val luma = (0.2126 * r + 0.7152 * g + 0.0722 * b).coerceIn(0.0, 1.0)
                val bin = (luma * 255.0).toInt().coerceIn(0, 255)
                histogram[bin]++

                if (bin <= 10) shadowClipped++
                if (bin >= 245) highlightClipped++

                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                val sat = if (maxC > 0.001) (maxC - minC) / maxC else 0.0

                // Rec.709 Cb/Cr skin detection
                val cb = 0.5 - 0.114572 * r - 0.385428 * g + 0.5 * b
                val cr = 0.5 + 0.5 * r - 0.454153 * g - 0.045847 * b
                if (cb in 0.32..0.49 && cr in 0.53..0.67 && r > g && r - b > 0.06 && luma in 0.12..0.88) {
                    skinPixels++
                }

                sumLuma += luma
                sumR += r
                sumG += g
                sumB += b
                sumSat += sat
                totalSamples++
                i += step
            }
        }

        if (totalSamples == 0L) {
            return HistogramStats(
                lumaHistogram = histogram,
                totalPixels = 0L,
                meanLuma = 0.5f,
                lumaP05 = 0.1f,
                lumaP50 = 0.5f,
                lumaP95 = 0.9f,
                shadowClipFraction = 0f,
                highlightClipFraction = 0f,
                meanRed = 0.5f,
                meanGreen = 0.5f,
                meanBlue = 0.5f,
                meanSaturation = 0.3f,
                skinPixelFraction = 0f
            )
        }

        return HistogramStats(
            lumaHistogram = histogram,
            totalPixels = totalSamples,
            meanLuma = (sumLuma / totalSamples).toFloat(),
            lumaP05 = percentile(histogram, totalSamples, 0.05),
            lumaP50 = percentile(histogram, totalSamples, 0.50),
            lumaP95 = percentile(histogram, totalSamples, 0.95),
            shadowClipFraction = (shadowClipped.toDouble() / totalSamples).toFloat(),
            highlightClipFraction = (highlightClipped.toDouble() / totalSamples).toFloat(),
            meanRed = (sumR / totalSamples).toFloat(),
            meanGreen = (sumG / totalSamples).toFloat(),
            meanBlue = (sumB / totalSamples).toFloat(),
            meanSaturation = (sumSat / totalSamples).toFloat(),
            skinPixelFraction = (skinPixels.toDouble() / totalSamples).toFloat()
        )
    }

    /**
     * Generates deterministic, skin-safe, HDR-safe color grading parameters from local histogram statistics.
     */
    fun computeAutoGrade(
        stats: HistogramStats,
        isHdr: Boolean,
        isArabic: Boolean
    ): ColorGradingParams {
        val targetMidLuma = 0.46f
        val safeMean = stats.meanLuma.coerceIn(0.06f, 0.94f)

        // 1. Exposure: log2 correction toward balanced midtones, damped to stay natural
        var rawExposure = (ln(targetMidLuma / safeMean) / ln(2.0f)) * 0.45f
        if (stats.highlightClipFraction > 0.07f && rawExposure > 0f) {
            // Do not push exposure up when highlights are already near clipping
            rawExposure *= (1.0f - (stats.highlightClipFraction * 4f).coerceAtMost(0.85f))
        }
        val exposure = round2(rawExposure.coerceIn(-0.85f, 0.90f))

        // 2. Shadows recovery for underexposed/crushed scenes
        val shadows = when {
            stats.lumaP05 < 0.06f && stats.shadowClipFraction > 0.14f -> 0.34f
            stats.lumaP05 < 0.10f || stats.meanLuma < 0.30f -> 0.22f
            stats.lumaP05 > 0.22f -> -0.10f // Lifted/hazy blacks -> gently anchor
            else -> 0.06f
        }

        // 3. Highlights protection for hot skies or HDR-to-SDR safety
        var highlights = when {
            stats.highlightClipFraction > 0.10f || stats.lumaP95 > 0.95f -> -0.35f
            stats.highlightClipFraction > 0.04f || stats.lumaP95 > 0.88f -> -0.20f
            stats.lumaP95 < 0.65f -> 0.12f
            else -> -0.06f
        }
        if (isHdr) {
            highlights = (highlights - 0.14f).coerceIn(-0.65f, 0.10f)
        }
        highlights = round2(highlights)

        // 4. Contrast based on effective dynamic spread (P95 - P05)
        val dynamicSpread = (stats.lumaP95 - stats.lumaP05).coerceIn(0.05f, 1.0f)
        val contrast = round2(
            when {
                dynamicSpread < 0.45f -> 1.20f
                dynamicSpread < 0.62f -> 1.12f
                dynamicSpread > 0.88f && stats.shadowClipFraction > 0.08f && stats.highlightClipFraction > 0.06f -> 0.94f
                else -> 1.05f
            }
        )

        // 5. White balance / Warmth cast correction (guarded on portrait/skin-heavy shots)
        val rbDelta = stats.meanRed - stats.meanBlue
        val wbDamping = if (stats.skinPixelFraction > 0.14f) 0.35f else 0.70f
        val warmth = round2(
            when {
                rbDelta > 0.09f -> (-(rbDelta - 0.04f) * 1.6f * wbDamping).coerceIn(-0.35f, 0f)
                rbDelta < -0.07f -> ((-(rbDelta + 0.03f)) * 1.6f * wbDamping).coerceIn(0f, 0.35f)
                else -> 0.02f
            }
        )

        // 6. Vibrance-first color boost (protects already-saturated areas and skin)
        val saturation = round2(
            when {
                stats.meanSaturation < 0.18f -> 1.12f
                stats.meanSaturation < 0.28f -> 1.06f
                stats.meanSaturation > 0.58f -> 0.90f
                else -> 1.02f
            }
        )
        val vibrance = round2(
            when {
                stats.meanSaturation < 0.22f -> 0.26f
                stats.meanSaturation < 0.36f -> 0.16f
                stats.meanSaturation > 0.55f -> -0.08f
                else -> 0.10f
            }
        )

        // 7. Adaptive micro-sharpness (restrained on very dark footage to avoid sharpening sensor noise)
        val sharpness = round2(
            when {
                stats.meanLuma < 0.22f -> 0.06f
                else -> 0.16f
            }
        )

        val reasoning = buildReasoning(
            isArabic = isArabic,
            exposure = exposure,
            contrast = contrast,
            highlights = highlights,
            shadows = shadows,
            warmth = warmth,
            isHdr = isHdr
        )

        return ColorGradingParams(
            exposure = exposure,
            contrast = contrast,
            saturation = saturation,
            vibrance = vibrance,
            warmth = warmth,
            highlights = highlights,
            shadows = shadows,
            sharpness = sharpness,
            skinToneProtect = true,
            reasoning = reasoning
        ).sanitized()
    }

    private fun buildReasoning(
        isArabic: Boolean,
        exposure: Float,
        contrast: Float,
        highlights: Float,
        shadows: Float,
        warmth: Float,
        isHdr: Boolean
    ): String {
        val notes = mutableListOf<String>()
        if (isArabic) {
            if (exposure > 0.12f) notes += "رفع التعريض المتوازن"
            else if (exposure < -0.12f) notes += "خفض التعريض لتجنب الاحتراق"
            if (shadows > 0.15f) notes += "استعادة تفاصيل الظلال"
            if (highlights < -0.15f) notes += "حماية الإضاءات العالية"
            if (contrast > 1.08f) notes += "تعزيز التباين للمشهد المسطّح"
            if (warmth > 0.08f) notes += "تدفئة توازن اللون الأبيض"
            else if (warmth < -0.08f) notes += "تبريد توازن اللون الأبيض"
            if (isHdr) notes += "حماية HDR إلى SDR"
            val summary = if (notes.isEmpty()) "توازن طبيعي مع حماية لون البشرة" else notes.joinToString("، ")
            return "تحليل محلي بالهيستوغرام: $summary."
        } else {
            if (exposure > 0.12f) notes += "lifted underexposed midtones"
            else if (exposure < -0.12f) notes += "pulled down bright exposure"
            if (shadows > 0.15f) notes += "recovered shadow detail"
            if (highlights < -0.15f) notes += "protected highlights"
            if (contrast > 1.08f) notes += "expanded flat contrast"
            if (warmth > 0.08f) notes += "warmed cool color cast"
            else if (warmth < -0.08f) notes += "neutralized warm color cast"
            if (isHdr) notes += "applied HDR-to-SDR roll-off"
            val summary = if (notes.isEmpty()) "balanced tonal curve with skin-tone protection" else notes.joinToString(", ")
            return "Local histogram analysis: $summary."
        }
    }

    private fun percentile(histogram: IntArray, total: Long, fraction: Double): Float {
        val target = (total * fraction).toLong().coerceAtLeast(1L)
        var cumulative = 0L
        for (bin in histogram.indices) {
            cumulative += histogram[bin]
            if (cumulative >= target) {
                return bin / 255.0f
            }
        }
        return 1.0f
    }

    private fun round2(v: Float): Float = round(v * 100f) / 100f
}
