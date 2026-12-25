package com.chromapro.studio

import com.chromapro.studio.image.TargetSizeBinarySearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageOptimizerLogicTest {

    @Test
    fun binarySearchFindsHighestQualityUnderTargetBytes() {
        // Synthetic monotonic encoder: size(q) = q * 10_000 bytes
        val result = TargetSizeBinarySearch.solve(
            targetMaxBytes = 500_000L, // 500 KB -> optimal q = 50
            minQuality = 18,
            maxQuality = 96,
            sizeOf = { it.toLong() },
            encodeAtQuality = { q -> q * 10_000 }
        )

        assertTrue(result.metTarget)
        assertEquals(50, result.quality)
        assertEquals(500_000L, result.byteSize)
        assertTrue("Expected <= 8 iterations, got ${result.iterations}", result.iterations <= 8)
    }

    @Test
    fun binarySearchTakesOneIterationWhenMaxQualityAlreadyFits() {
        val result = TargetSizeBinarySearch.solve(
            targetMaxBytes = 2_000_000L,
            minQuality = 18,
            maxQuality = 95,
            sizeOf = { it.toLong() },
            encodeAtQuality = { q -> q * 5_000 }
        )

        assertTrue(result.metTarget)
        assertEquals(95, result.quality)
        assertEquals(1, result.iterations)
    }

    @Test
    fun binarySearchReturnsSmallestPayloadWhenTargetIsUnreachable() {
        val result = TargetSizeBinarySearch.solve(
            targetMaxBytes = 50_000L,
            minQuality = 20,
            maxQuality = 95,
            sizeOf = { it.toLong() },
            encodeAtQuality = { q -> 100_000 + q * 3_000 }
        )

        assertFalse(result.metTarget)
        assertEquals(20, result.quality)
        assertEquals(160_000L, result.byteSize)
    }

    @Test
    fun scaledDimensionsNeverUpscaleAndPreserveAspectRatio() {
        // 50MP landscape 8000x6000 capped at 2048px -> 2048x1536
        assertEquals(2048 to 1536, TargetSizeBinarySearch.computeScaledDimensions(8000, 6000, 2048))
        // Small 800x600 photo capped at 2048px -> stays 800x600 (never upscales)
        assertEquals(800 to 600, TargetSizeBinarySearch.computeScaledDimensions(800, 600, 2048))
        // Original null cap -> untouched
        assertEquals(4000 to 3000, TargetSizeBinarySearch.computeScaledDimensions(4000, 3000, null))
    }

    @Test
    fun inSampleSizeProtectsMemoryForHighMegapixelPhotos() {
        // 8192x6144 decoded for 1280px preview -> inSampleSize = 4
        assertEquals(4, TargetSizeBinarySearch.computeInSampleSize(8192, 6144, 1280))
        // 1920x1080 decoded for 1280px preview -> inSampleSize = 1
        assertEquals(1, TargetSizeBinarySearch.computeInSampleSize(1920, 1080, 1280))
    }
}
