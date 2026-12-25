package com.chromapro.studio.model

/**
 * Built-in GPU LUT-style cinematic looks executed directly inside the OpenGL fragment shader
 * with real-time 0–100% intensity blending.
 */
enum class CinematicLutPreset(val shaderId: Int) {
    NONE(0),
    CINEMA_TEAL_ORANGE(1),
    WARM_FILM(2),
    CLEAN_VLOG(3),
    MOODY_DARK(4),
    VIBRANT_HDR(5), // Displayed as "Crisp HDR"
    BW_NOIR(6);

    companion object {
        fun fromNameOrNone(name: String?): CinematicLutPreset {
            return entries.firstOrNull { it.name == name } ?: NONE
        }
    }
}

/**
 * Quick framing / aspect ratio options applied via Media3 Presentation GPU effects
 * both in live ExoPlayer preview and Media3 Transformer export.
 */
enum class AspectRatioOption(val ratio: Float?, val shortLabel: String) {
    ORIGINAL(null, "Original"),
    REELS_9_16(9f / 16f, "9:16"),
    YOUTUBE_16_9(16f / 9f, "16:9"),
    SQUARE_1_1(1f, "1:1"),
    PORTRAIT_4_5(4f / 5f, "4:5");

    companion object {
        fun fromNameOrOriginal(name: String?): AspectRatioOption {
            return entries.firstOrNull { it.name == name } ?: ORIGINAL
        }
    }
}

enum class VideoAudioMode {
    KEEP_AUDIO,
    MUTE_AUDIO,
    EXTRACT_AUDIO_ONLY
}

data class VideoTrimRange(
    val startMs: Long = 0L,
    val endMs: Long = 0L
) {
    fun hasActiveTrim(durationMs: Long): Boolean {
        if (durationMs <= 500L) return false
        val effEnd = if (endMs <= 0L) durationMs else endMs.coerceAtMost(durationMs)
        return startMs > 100L || effEnd < (durationMs - 100L)
    }

    fun effectiveDurationMs(totalDurationMs: Long): Long {
        if (totalDurationMs <= 0L) return 0L
        val safeStart = startMs.coerceIn(0L, totalDurationMs)
        val safeEnd = if (endMs <= 0L) totalDurationMs else endMs.coerceIn(safeStart, totalDurationMs)
        return (safeEnd - safeStart).coerceAtLeast(0L)
    }
}

enum class ExposureZone {
    UNDEREXPOSED,
    BALANCED,
    HOT_HIGHLIGHTS
}

data class LiveLumaReading(
    val effectiveLuma: Float,       // 0.0 .. 1.0
    val estimatedEvShift: Float,    // -2.0 .. +2.0
    val highlightHeadroom: Float,   // 0.0 .. 1.0
    val zone: ExposureZone
) {
    val isHighlightClippingWarning: Boolean
        get() = zone == ExposureZone.HOT_HIGHLIGHTS || highlightHeadroom < 0.06f
}

/**
 * Computes real-time graded luminance & EV indicator from local video histogram stats
 * and current GPU shader parameters (exposure, shadows, highlights, contrast, LUT).
 */
object LiveLumaEstimator {

    fun estimate(
        baseMeanLuma: Float,
        baseP95: Float,
        params: ColorGradingParams,
        lutPreset: CinematicLutPreset,
        lutIntensity: Float
    ): LiveLumaReading {
        val p = params.sanitized()
        val intensity = lutIntensity.coerceIn(0f, 1f)

        val lutLumaDelta = when (lutPreset) {
            CinematicLutPreset.NONE -> 0f
            CinematicLutPreset.CINEMA_TEAL_ORANGE -> -0.02f * intensity
            CinematicLutPreset.WARM_FILM -> 0.03f * intensity
            CinematicLutPreset.CLEAN_VLOG -> 0.05f * intensity
            CinematicLutPreset.MOODY_DARK -> -0.10f * intensity
            CinematicLutPreset.VIBRANT_HDR -> 0.03f * intensity
            CinematicLutPreset.BW_NOIR -> -0.04f * intensity
        }

        val expScale = Math.pow(2.0, p.exposure.toDouble() * 0.45).toFloat()
        var luma = (baseMeanLuma * expScale).coerceIn(0f, 1f)
        luma += p.shadows * 0.14f * (1f - luma)
        luma += p.highlights * 0.12f * luma
        luma = ((luma - 0.5f) * p.contrast + 0.5f) + lutLumaDelta
        luma = luma.coerceIn(0.01f, 0.99f)

        val p95Graded = ((baseP95 * expScale) + p.highlights * 0.22f + lutLumaDelta).coerceIn(0f, 1.2f)
        val evShift = (p.exposure + p.shadows * 0.35f + p.highlights * 0.25f + lutLumaDelta * 2.5f)
            .coerceIn(-2.0f, 2.0f)

        val zone = when {
            luma < 0.26f -> ExposureZone.UNDEREXPOSED
            luma > 0.78f || p95Graded > 0.97f -> ExposureZone.HOT_HIGHLIGHTS
            else -> ExposureZone.BALANCED
        }

        return LiveLumaReading(
            effectiveLuma = luma,
            estimatedEvShift = evShift,
            highlightHeadroom = (1f - p95Graded).coerceIn(0f, 1f),
            zone = zone
        )
    }
}
