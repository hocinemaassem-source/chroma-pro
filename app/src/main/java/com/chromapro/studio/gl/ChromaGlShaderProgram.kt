package com.chromapro.studio.gl

import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import com.chromapro.studio.model.ColorGradingParams
import java.util.concurrent.atomic.AtomicReference

/**
 * Thread-safe uniform payload shared between UI/ViewModel thread and Media3 GL rendering thread.
 */
data class GradingRenderState(
    val params: ColorGradingParams = ColorGradingParams.Neutral,
    val splitEnabled: Boolean = false,
    val splitPosition: Float = 0.5f,
    val bypass: Boolean = false,
    val hdrToneSafe: Boolean = false
)

/**
 * Media3 GPU GlShaderProgram executing CHROMA PRO's OpenGL ES 3.0 fragment shader.
 */
@OptIn(UnstableApi::class)
class ChromaGlShaderProgram(
    useHdr: Boolean,
    private val stateRef: AtomicReference<GradingRenderState>
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private val glProgram: GlProgram
    private var outputWidth: Int = 1
    private var outputHeight: Int = 1

    init {
        try {
            glProgram = GlProgram(
                ChromaShaderSource.VERTEX_SHADER_GLSL_300,
                ChromaShaderSource.FRAGMENT_SHADER_GLSL_300
            )
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        outputWidth = inputWidth.coerceAtLeast(1)
        outputHeight = inputHeight.coerceAtLeast(1)
        return Size(outputWidth, outputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val state = stateRef.get()
        val p = state.params.sanitized()
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            glProgram.setFloatsUniform(
                "uTexelSize",
                floatArrayOf(1.0f / outputWidth.toFloat(), 1.0f / outputHeight.toFloat())
            )
            glProgram.setFloatUniform("uExposure", p.exposure)
            glProgram.setFloatUniform("uContrast", p.contrast)
            glProgram.setFloatUniform("uSaturation", p.saturation)
            glProgram.setFloatUniform("uVibrance", p.vibrance)
            glProgram.setFloatUniform("uWarmth", p.warmth)
            glProgram.setFloatUniform("uHighlights", p.highlights)
            glProgram.setFloatUniform("uShadows", p.shadows)
            glProgram.setFloatUniform("uSharpness", p.sharpness)
            glProgram.setIntUniform("uSkinToneProtect", if (p.skinToneProtect) 1 else 0)
            glProgram.setIntUniform("uHdrToneSafe", if (state.hdrToneSafe) 1 else 0)
            glProgram.setIntUniform("uSplitEnabled", if (state.splitEnabled) 1 else 0)
            glProgram.setFloatUniform("uSplitPosition", state.splitPosition.coerceIn(0.0f, 1.0f))
            glProgram.setIntUniform("uBypass", if (state.bypass) 1 else 0)

            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    @Throws(VideoFrameProcessingException::class)
    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }
}
