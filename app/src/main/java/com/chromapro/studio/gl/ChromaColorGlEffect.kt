package com.chromapro.studio.gl

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.chromapro.studio.model.ColorGradingParams
import java.util.concurrent.atomic.AtomicReference

/**
 * Media3 GlEffect wrapper for CHROMA PRO.
 *
 * - For live ExoPlayer preview: created once with a shared AtomicReference<GradingRenderState>
 *   so slider drags and split-compare gestures update GPU uniforms lock-free at 60fps.
 * - For Media3 Transformer export: created via [forExport] with a frozen GradingRenderState
 *   where splitEnabled = false and bypass = false.
 */
@OptIn(UnstableApi::class)
class ChromaColorGlEffect(
    private val stateRef: AtomicReference<GradingRenderState>,
    private val allowNoOpOptimization: Boolean = false
) : GlEffect {

    @Throws(VideoFrameProcessingException::class)
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ChromaGlShaderProgram(useHdr = useHdr, stateRef = stateRef)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        if (!allowNoOpOptimization) return false
        val state = stateRef.get()
        return state.bypass || (!state.splitEnabled && state.params.isIdentity())
    }

    companion object {
        fun forLivePreview(stateRef: AtomicReference<GradingRenderState>): ChromaColorGlEffect {
            // Never short-circuit as no-op during live preview so slider changes take effect immediately
            return ChromaColorGlEffect(stateRef = stateRef, allowNoOpOptimization = false)
        }

        fun forExport(
            params: ColorGradingParams,
            hdrToneSafe: Boolean
        ): ChromaColorGlEffect {
            val frozen = AtomicReference(
                GradingRenderState(
                    params = params.sanitized(),
                    splitEnabled = false,
                    splitPosition = 1.0f,
                    bypass = false,
                    hdrToneSafe = hdrToneSafe
                )
            )
            return ChromaColorGlEffect(stateRef = frozen, allowNoOpOptimization = true)
        }
    }
}
