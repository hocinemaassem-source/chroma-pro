package com.chromapro.studio

import com.chromapro.studio.ai.OfflineHistogramAnalyzer
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineHistogramAnalyzerTest {

    private fun solidFrame(r: Int, g: Int, b: Int, count: Int = 2500): IntArray {
        val argb = (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
        return IntArray(count) { argb }
    }

    @Test
    fun darkUnderexposedFrameLiftsExposureAndShadows() {
        val stats = OfflineHistogramAnalyzer.computeStatsFromArgb(
            framesArgb = listOf(solidFrame(28, 28, 30)),
            stride = 1
        )
        val grade = OfflineHistogramAnalyzer.computeAutoGrade(
            stats = stats,
            isHdr = false,
            isArabic = false
        )

        assertTrue("Expected positive exposure lift, got ${grade.exposure}", grade.exposure > 0.25f)
        assertTrue("Expected positive shadow recovery, got ${grade.shadows}", grade.shadows > 0.15f)
        assertTrue("Expected low sharpness on dark noisy footage", grade.sharpness <= 0.10f)
        assertTrue(grade.skinToneProtect)
        assertTrue(grade.reasoning.contains("Local histogram analysis"))
    }

    @Test
    fun overexposedBrightFramePullsExposureAndHighlightsDown() {
        val stats = OfflineHistogramAnalyzer.computeStatsFromArgb(
            framesArgb = listOf(solidFrame(248, 248, 248)),
            stride = 1
        )
        val grade = OfflineHistogramAnalyzer.computeAutoGrade(
            stats = stats,
            isHdr = false,
            isArabic = true
        )

        assertTrue("Expected negative exposure pull, got ${grade.exposure}", grade.exposure < -0.25f)
        assertTrue("Expected negative highlight recovery, got ${grade.highlights}", grade.highlights <= -0.25f)
        assertTrue("Expected Arabic reasoning", grade.reasoning.contains("تحليل محلي"))
    }

    @Test
    fun coolBlueCastAppliesPositiveWarmthAndHdrProtectsHighlights() {
        val stats = OfflineHistogramAnalyzer.computeStatsFromArgb(
            framesArgb = listOf(solidFrame(85, 115, 165)),
            stride = 1
        )
        val grade = OfflineHistogramAnalyzer.computeAutoGrade(
            stats = stats,
            isHdr = true,
            isArabic = false
        )

        assertTrue("Expected positive warmth for cool blue cast, got ${grade.warmth}", grade.warmth > 0.05f)
        assertTrue("Expected HDR highlight protection, got ${grade.highlights}", grade.highlights < 0.0f)
    }

    @Test
    fun flatMidGrayFrameExpandsContrastAndVibrance() {
        val stats = OfflineHistogramAnalyzer.computeStatsFromArgb(
            framesArgb = listOf(solidFrame(118, 120, 119)),
            stride = 1
        )
        val grade = OfflineHistogramAnalyzer.computeAutoGrade(
            stats = stats,
            isHdr = false,
            isArabic = false
        )

        assertTrue("Expected contrast expansion on flat frame, got ${grade.contrast}", grade.contrast >= 1.15f)
        assertTrue("Expected vibrance lift on desaturated frame, got ${grade.vibrance}", grade.vibrance >= 0.20f)
    }
}
