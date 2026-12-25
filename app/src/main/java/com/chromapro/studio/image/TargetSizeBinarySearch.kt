package com.chromapro.studio.image

import kotlin.math.max
import kotlin.math.roundToInt

data class BinarySearchEncodeResult<T>(
    val payload: T,
    val quality: Int,
    val byteSize: Long,
    val metTarget: Boolean,
    val iterations: Int
)

/**
 * Pure-Kotlin target-size binary search solver & OOM-safe bitmap dimension math.
 * 100% JVM unit-testable with zero Android framework dependencies.
 */
object TargetSizeBinarySearch {

    /**
     * Finds the highest perceptual quality in [minQuality..maxQuality] whose encoded size
     * fits within [targetMaxBytes], preserving full resolution.
     *
     * Runs in O(log2(maxQuality - minQuality)) (~6–7 encodes max).
     */
    fun <T> solve(
        targetMaxBytes: Long,
        minQuality: Int = 18,
        maxQuality: Int = 96,
        sizeOf: (T) -> Long,
        encodeAtQuality: (Int) -> T
    ): BinarySearchEncodeResult<T> {
        val loBound = minQuality.coerceIn(5, 95)
        val hiBound = maxQuality.coerceIn(loBound, 100)
        val safeTarget = targetMaxBytes.coerceAtLeast(1024L)

        // Fast check: if maxQuality already fits under target, return immediately (1 encode)
        var iterations = 1
        val topPayload = encodeAtQuality(hiBound)
        val topSize = sizeOf(topPayload)
        if (topSize <= safeTarget) {
            return BinarySearchEncodeResult(
                payload = topPayload,
                quality = hiBound,
                byteSize = topSize,
                metTarget = true,
                iterations = iterations
            )
        }

        var lo = loBound
        var hi = hiBound - 1
        var bestPayload: T? = null
        var bestQuality = loBound
        var bestSize = Long.MAX_VALUE

        var smallestPayload = topPayload
        var smallestQuality = hiBound
        var smallestSize = topSize

        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            iterations++
            val candidate = encodeAtQuality(mid)
            val sz = sizeOf(candidate)

            if (sz < smallestSize) {
                smallestPayload = candidate
                smallestQuality = mid
                smallestSize = sz
            }

            if (sz <= safeTarget) {
                bestPayload = candidate
                bestQuality = mid
                bestSize = sz
                lo = mid + 1 // Try higher quality while staying under target
            } else {
                hi = mid - 1 // Too big -> lower quality
            }
        }

        return if (bestPayload != null) {
            BinarySearchEncodeResult(
                payload = bestPayload,
                quality = bestQuality,
                byteSize = bestSize,
                metTarget = true,
                iterations = iterations
            )
        } else {
            BinarySearchEncodeResult(
                payload = smallestPayload,
                quality = smallestQuality,
                byteSize = smallestSize,
                metTarget = false,
                iterations = iterations
            )
        }
    }

    /**
     * Scales (width, height) down to fit [maxEdgePx] on the longest side without ever upscaling.
     */
    fun computeScaledDimensions(
        width: Int,
        height: Int,
        maxEdgePx: Int?
    ): Pair<Int, Int> {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val cap = maxEdgePx?.coerceAtLeast(64) ?: return safeW to safeH
        val longest = max(safeW, safeH)
        if (longest <= cap) return safeW to safeH
        val scale = cap.toDouble() / longest.toDouble()
        val outW = (safeW * scale).roundToInt().coerceAtLeast(2)
        val outH = (safeH * scale).roundToInt().coerceAtLeast(2)
        return outW to outH
    }

    /**
     * Computes power-of-two BitmapFactory inSampleSize so decoding huge 50MP–200MP camera
     * photos never spikes RAM or causes OutOfMemoryError.
     */
    fun computeInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        targetMaxEdge: Int
    ): Int {
        var inSampleSize = 1
        val longest = max(rawWidth, rawHeight)
        val safeTarget = targetMaxEdge.coerceAtLeast(128)
        while ((longest / (inSampleSize * 2)) >= safeTarget) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
