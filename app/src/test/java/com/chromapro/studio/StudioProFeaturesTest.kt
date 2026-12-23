package com.chromapro.studio

import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import com.chromapro.studio.model.ExposureZone
import com.chromapro.studio.model.LiveLumaEstimator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioProFeaturesTest {

    @Test
    fun liveLumaEstimatorTracksExposureZonesAccurately() {
        val dark = LiveLumaEstimator.estimate(
            baseMeanLuma = 0.14f,
            baseP95 = 0.40f,
            params = ColorGradingParams.Neutral,
            lutPreset = CinematicLutPreset.NONE,
            lutIntensity = 0f
        )
        assertEquals(ExposureZone.UNDEREXPOSED, dark.zone)

        val balanced = LiveLumaEstimator.estimate(
            baseMeanLuma = 0.46f,
            baseP95 = 0.80f,
            params = ColorGradingParams.Neutral,
            lutPreset = CinematicLutPreset.CINEMA_TEAL_ORANGE,
            lutIntensity = 0.75f
        )
        assertEquals(ExposureZone.BALANCED, balanced.zone)

        val clipped = LiveLumaEstimator.estimate(
            baseMeanLuma = 0.70f,
            baseP95 = 0.96f,
            params = ColorGradingParams(exposure = 1.4f),
            lutPreset = CinematicLutPreset.VIBRANT_HDR,
            lutIntensity = 1.0f
        )
        assertEquals(ExposureZone.HOT_HIGHLIGHTS, clipped.zone)
        assertTrue(clipped.estimatedEvShift > 1.0f)
    }

    @Test
    fun cinematicLutPresetsHaveUniqueShaderIds() {
        val ids = CinematicLutPreset.entries.map { it.shaderId }.toSet()
        assertEquals(7, ids.size) // NONE + 6 cinematic looks
    }
}
