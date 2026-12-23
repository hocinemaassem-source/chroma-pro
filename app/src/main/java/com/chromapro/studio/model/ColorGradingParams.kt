package com.chromapro.studio.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Color grading parameters shared between:
 * 1. Gemini 2.5 Flash Structured JSON Output
 * 2. Offline Histogram Auto-Enhancement Engine
 * 3. Custom OpenGL ES 3.0 GLSL Fragment Shader uniforms
 * 4. Manual Jetpack Compose studio sliders
 */
@Serializable
data class ColorGradingParams(
    val exposure: Float = 0.0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val vibrance: Float = 0.0f,
    val warmth: Float = 0.0f,
    val highlights: Float = 0.0f,
    val shadows: Float = 0.0f,
    val sharpness: Float = 0.0f,
    val skinToneProtect: Boolean = true,
    val reasoning: String = ""
) {
    /**
     * Clamps every parameter to safe, artifact-free studio bounds and replaces NaN/Infinite values.
     */
    fun sanitized(): ColorGradingParams = ColorGradingParams(
        exposure = safeClamp(exposure, EXPOSURE_MIN, EXPOSURE_MAX, 0.0f),
        contrast = safeClamp(contrast, CONTRAST_MIN, CONTRAST_MAX, 1.0f),
        saturation = safeClamp(saturation, SATURATION_MIN, SATURATION_MAX, 1.0f),
        vibrance = safeClamp(vibrance, VIBRANCE_MIN, VIBRANCE_MAX, 0.0f),
        warmth = safeClamp(warmth, WARMTH_MIN, WARMTH_MAX, 0.0f),
        highlights = safeClamp(highlights, HIGHLIGHTS_MIN, HIGHLIGHTS_MAX, 0.0f),
        shadows = safeClamp(shadows, SHADOWS_MIN, SHADOWS_MAX, 0.0f),
        sharpness = safeClamp(sharpness, SHARPNESS_MIN, SHARPNESS_MAX, 0.0f),
        skinToneProtect = skinToneProtect,
        reasoning = reasoning.trim().take(400)
    )

    fun isIdentity(epsilon: Float = 0.005f): Boolean {
        return abs(exposure) < epsilon &&
            abs(contrast - 1.0f) < epsilon &&
            abs(saturation - 1.0f) < epsilon &&
            abs(vibrance) < epsilon &&
            abs(warmth) < epsilon &&
            abs(highlights) < epsilon &&
            abs(shadows) < epsilon &&
            abs(sharpness) < epsilon
    }

    companion object {
        const val EXPOSURE_MIN = -2.0f
        const val EXPOSURE_MAX = 2.0f

        const val CONTRAST_MIN = 0.5f
        const val CONTRAST_MAX = 1.6f

        const val SATURATION_MIN = 0.0f
        const val SATURATION_MAX = 2.0f

        const val VIBRANCE_MIN = -1.0f
        const val VIBRANCE_MAX = 1.0f

        const val WARMTH_MIN = -1.0f
        const val WARMTH_MAX = 1.0f

        const val HIGHLIGHTS_MIN = -1.0f
        const val HIGHLIGHTS_MAX = 1.0f

        const val SHADOWS_MIN = -1.0f
        const val SHADOWS_MAX = 1.0f

        const val SHARPNESS_MIN = 0.0f
        const val SHARPNESS_MAX = 1.0f

        val Neutral = ColorGradingParams()

        val CinemaTealWarm = ColorGradingParams(
            exposure = 0.05f,
            contrast = 1.14f,
            saturation = 0.96f,
            vibrance = 0.18f,
            warmth = 0.16f,
            highlights = -0.18f,
            shadows = 0.10f,
            sharpness = 0.18f,
            skinToneProtect = true
        )

        val SocialVivid = ColorGradingParams(
            exposure = 0.10f,
            contrast = 1.10f,
            saturation = 1.14f,
            vibrance = 0.25f,
            warmth = 0.06f,
            highlights = -0.10f,
            shadows = 0.14f,
            sharpness = 0.24f,
            skinToneProtect = true
        )

        val FilmicSoft = ColorGradingParams(
            exposure = 0.0f,
            contrast = 0.96f,
            saturation = 0.90f,
            vibrance = 0.12f,
            warmth = 0.10f,
            highlights = -0.25f,
            shadows = 0.18f,
            sharpness = 0.08f,
            skinToneProtect = true
        )

        val NightRecovery = ColorGradingParams(
            exposure = 0.42f,
            contrast = 1.08f,
            saturation = 1.04f,
            vibrance = 0.16f,
            warmth = -0.06f,
            highlights = -0.22f,
            shadows = 0.40f,
            sharpness = 0.15f,
            skinToneProtect = true
        )

        private fun safeClamp(value: Float, min: Float, max: Float, fallback: Float): Float {
            if (!value.isFinite()) return fallback
            return value.coerceIn(min, max)
        }
    }
}
