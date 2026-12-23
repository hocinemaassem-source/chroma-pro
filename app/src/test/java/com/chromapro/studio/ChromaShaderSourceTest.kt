package com.chromapro.studio

import com.chromapro.studio.gl.ChromaShaderSource
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromaShaderSourceTest {

    @Test
    fun shadersUseOpenGlEs300AndEs100FallbackWithAllLutAndGradingUniforms() {
        val vs300 = ChromaShaderSource.VERTEX_SHADER_GLSL_300
        val fs300 = ChromaShaderSource.FRAGMENT_SHADER_GLSL_300
        val vs100 = ChromaShaderSource.VERTEX_SHADER_GLSL_100
        val fs100 = ChromaShaderSource.FRAGMENT_SHADER_GLSL_100

        assertTrue(vs300.startsWith("#version 300 es"))
        assertTrue(fs300.startsWith("#version 300 es"))
        assertTrue(fs300.contains("out vec4 fragColor;"))

        // Qualcomm Adreno strict check: precision mediump float MUST precede in/out/varying/uniform
        assertTrue(fs300.indexOf("precision mediump float;") in 1 until fs300.indexOf("in vec2 vTexSamplingCoord;"))
        assertTrue(fs100.indexOf("precision mediump float;") in 0 until fs100.indexOf("varying vec2 vTexSamplingCoord;"))

        assertTrue(vs100.contains("attribute vec4 aFramePosition;"))
        assertTrue(fs100.contains("texture2D(uTexSampler"))
        assertTrue(fs100.contains("gl_FragColor"))

        val requiredUniforms = listOf(
            "uTexSampler",
            "uTexelSize",
            "uExposure",
            "uContrast",
            "uSaturation",
            "uVibrance",
            "uWarmth",
            "uHighlights",
            "uShadows",
            "uSharpness",
            "uSkinToneProtect",
            "uHdrToneSafe",
            "uLutStyle",
            "uLutIntensity",
            "uSplitEnabled",
            "uSplitPosition",
            "uBypass"
        )
        for (uniform in requiredUniforms) {
            assertTrue("Missing uniform $uniform in ES 3.00 shader", fs300.contains(uniform))
            assertTrue("Missing uniform $uniform in ES 1.00 shader", fs100.contains(uniform))
        }
        for (lutId in 1..6) {
            assertTrue("Missing LUT style $lutId", fs300.contains("uLutStyle == $lutId"))
        }
    }
}
