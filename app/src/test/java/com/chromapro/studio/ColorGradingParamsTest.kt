package com.chromapro.studio

import com.chromapro.studio.model.ColorGradingParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorGradingParamsTest {

    @Test
    fun neutralParamsAreIdentity() {
        assertTrue(ColorGradingParams.Neutral.isIdentity())
        assertFalse(ColorGradingParams.CinemaTealWarm.isIdentity())
    }

    @Test
    fun sanitizedClampsOutOfRangeAndNonFiniteValues() {
        val extreme = ColorGradingParams(
            exposure = 9.5f,
            contrast = Float.NaN,
            saturation = -3.0f,
            vibrance = Float.POSITIVE_INFINITY,
            warmth = -5.0f,
            highlights = 4.0f,
            shadows = Float.NEGATIVE_INFINITY,
            sharpness = 2.5f,
            skinToneProtect = true,
            reasoning = "  Pro test  "
        ).sanitized()

        assertEquals(ColorGradingParams.EXPOSURE_MAX, extreme.exposure, 0.0001f)
        assertEquals(1.0f, extreme.contrast, 0.0001f)
        assertEquals(ColorGradingParams.SATURATION_MIN, extreme.saturation, 0.0001f)
        assertEquals(0.0f, extreme.vibrance, 0.0001f)
        assertEquals(ColorGradingParams.WARMTH_MIN, extreme.warmth, 0.0001f)
        assertEquals(ColorGradingParams.HIGHLIGHTS_MAX, extreme.highlights, 0.0001f)
        assertEquals(0.0f, extreme.shadows, 0.0001f)
        assertEquals(ColorGradingParams.SHARPNESS_MAX, extreme.sharpness, 0.0001f)
        assertEquals("Pro test", extreme.reasoning)
    }
}
