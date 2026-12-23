package com.chromapro.studio.gl

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.chromapro.studio.model.CinematicLutPreset
import com.chromapro.studio.model.ColorGradingParams
import java.util.concurrent.atomic.AtomicReference

/**
 * Media3 GlEffect wrapper for CHROMA PRO.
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
        val hasLut = state.lutPreset != CinematicLutPreset.NONE && state.lutIntensity > 0.005f
        return state.bypass || (!state.splitEnabled && !hasLut && state.params.isIdentity())
    }

    companion object {
        fun forLivePreview(stateRef: AtomicReference<GradingRenderState>): ChromaColorGlEffect {
            return ChromaColorGlEffect(stateRef = stateRef, allowNoOpOptimization = false)
        }

        fun forExport(
            params: ColorGradingParams,
            lutPreset: CinematicLutPreset,
            lutIntensity: Float,
            hdrToneSafe: Boolean
        ): ChromaColorGlEffect {
            val frozen = AtomicReference(
                GradingRenderState(
                    params = params.sanitized(),
                    lutPreset = lutPreset,
                    lutIntensity = lutIntensity.coerceIn(0f, 1f),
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
