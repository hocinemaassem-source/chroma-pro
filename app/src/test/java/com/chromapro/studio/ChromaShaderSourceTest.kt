package com.chromapro.studio

import com.chromapro.studio.gl.ChromaShaderSource
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromaShaderSourceTest {

    @Test
    fun shadersUseOpenGlEs300AndDeclareAllGradingUniforms() {
        val vs = ChromaShaderSource.VERTEX_SHADER_GLSL_300
        val fs = ChromaShaderSource.FRAGMENT_SHADER_GLSL_300

        assertTrue(vs.startsWith("#version 300 es"))
        assertTrue(fs.startsWith("#version 300 es"))
        assertTrue(vs.contains("out vec2 vTexSamplingCoord;"))
        assertTrue(fs.contains("in vec2 vTexSamplingCoord;"))
        assertTrue(fs.contains("out vec4 fragColor;"))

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
            "uSplitEnabled",
            "uSplitPosition",
            "uBypass"
        )
        for (uniform in requiredUniforms) {
            assertTrue("Missing uniform $uniform in fragment shader", fs.contains(uniform))
        }
    }
}
