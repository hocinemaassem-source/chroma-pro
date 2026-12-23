package com.chromapro.studio.gl

/**
 * OpenGL ES 3.0 (#version 300 es) and automatic OpenGL ES 2.0 (#version 100) fallback
 * Vertex & Fragment Shaders for CHROMA PRO.
 *
 * Features executed 100% on the GPU:
 * - 5-tap luma-weighted unsharp mask sharpness
 * - Scene-referred EV exposure + ACES-inspired soft highlight roll-off
 * - Luminance-preserving warmth white balance
 * - Smooth Hermite shadows & highlights recovery
 * - Edge-guarded contrast
 * - Continuous YCbCr/hue skin-tone protected saturation & vibrance
 * - 6 Cinematic LUT-style color transforms with real-time 0–100% intensity blending:
 *     1 = Cinema Teal & Orange
 *     2 = Warm Film
 *     3 = Clean Vlog
 *     4 = Moody Dark
 *     5 = Vibrant HDR
 *     6 = B&W Noir
 * - Live Before/After Split-Screen comparison
 */
object ChromaShaderSource {

    const val VERTEX_SHADER_GLSL_300: String = """#version 300 es
in vec4 aFramePosition;
out vec2 vTexSamplingCoord;

void main() {
    gl_Position = aFramePosition;
    vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
}
"""

    const val VERTEX_SHADER_GLSL_100: String = """attribute vec4 aFramePosition;
varying vec2 vTexSamplingCoord;

void main() {
    gl_Position = aFramePosition;
    vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
}
"""

    private fun buildFragmentBody(sampleFn: String, outVar: String): String = """
precision highp float;

uniform sampler2D uTexSampler;
uniform vec2 uTexelSize;

// Color grading uniforms
uniform float uExposure;         // -2.0 .. +2.0 EV
uniform float uContrast;         //  0.5 ..  1.6 (neutral 1.0)
uniform float uSaturation;       //  0.0 ..  2.0 (neutral 1.0)
uniform float uVibrance;         // -1.0 .. +1.0 (neutral 0.0)
uniform float uWarmth;           // -1.0 .. +1.0 (neutral 0.0)
uniform float uHighlights;       // -1.0 .. +1.0 (neutral 0.0)
uniform float uShadows;          // -1.0 .. +1.0 (neutral 0.0)
uniform float uSharpness;        //  0.0 ..  1.0 (neutral 0.0)
uniform int uSkinToneProtect;    //  0 or 1
uniform int uHdrToneSafe;        //  0 or 1

// Cinematic LUT shader uniforms
uniform int uLutStyle;           //  0=None, 1=Teal&Orange, 2=WarmFilm, 3=CleanVlog, 4=MoodyDark, 5=VibrantHDR, 6=BWNoir
uniform float uLutIntensity;     //  0.0 .. 1.0

// Live preview compare uniforms (always 0 during export)
uniform int uSplitEnabled;       //  0 or 1
uniform float uSplitPosition;    //  0.0 .. 1.0
uniform int uBypass;             //  0 or 1

const vec3 LUMA_REC709 = vec3(0.2126, 0.7152, 0.0722);

float getLuma(vec3 rgb) {
    return dot(rgb, LUMA_REC709);
}

vec3 softShoulderRollOff(vec3 linearColor) {
    vec3 x = max(linearColor, vec3(0.0));
    vec3 threshold = vec3(0.85);
    vec3 excess = max(x - threshold, vec3(0.0));
    vec3 compressed = threshold + (excess / (1.0 + excess * 1.45)) * 0.42;
    return mix(x, compressed, step(threshold, x));
}

float computeSkinWeight(vec3 srgb) {
    float r = srgb.r;
    float g = srgb.g;
    float b = srgb.b;

    float cb = 0.5 - 0.114572 * r - 0.385428 * g + 0.500000 * b;
    float cr = 0.5 + 0.500000 * r - 0.454153 * g - 0.045847 * b;

    float dCb = (cb - 0.415) / 0.085;
    float dCr = (cr - 0.595) / 0.080;
    float chromaMatch = exp(-0.5 * (dCb * dCb + dCr * dCr));

    float maxC = max(r, max(g, b));
    float minC = min(r, min(g, b));
    float chroma = maxC - minC;
    float warmthGate = smoothstep(0.03, 0.14, r - b) * smoothstep(0.04, 0.16, chroma);
    float luma = getLuma(srgb);
    float lumaGate = smoothstep(0.05, 0.18, luma) * (1.0 - smoothstep(0.88, 0.99, luma));

    return clamp(chromaMatch * warmthGate * lumaGate, 0.0, 1.0);
}

vec3 applySharpness(vec3 centerRgb, vec2 uv) {
    if (uSharpness <= 0.001) {
        return centerRgb;
    }
    vec3 north = $sampleFn(uTexSampler, clamp(uv + vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
    vec3 south = $sampleFn(uTexSampler, clamp(uv - vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
    vec3 east  = $sampleFn(uTexSampler, clamp(uv + vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
    vec3 west  = $sampleFn(uTexSampler, clamp(uv - vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;

    vec3 blur = (north + south + east + west) * 0.25;
    float detail = clamp(getLuma(centerRgb) - getLuma(blur), -0.14, 0.14);
    return clamp(centerRgb + vec3(detail * uSharpness * 1.65), 0.0, 1.0);
}

vec3 sCurve(vec3 c, float strength) {
    vec3 curved = c * c * (3.0 - 2.0 * c);
    return mix(c, curved, clamp(strength, 0.0, 1.0));
}

vec3 applyCinematicLut(vec3 c, float skinWeight) {
    if (uLutStyle == 0 || uLutIntensity <= 0.001) {
        return c;
    }

    float luma = getLuma(c);
    float shadowW = 1.0 - smoothstep(0.0, 0.55, luma);
    float highW = smoothstep(0.45, 1.0, luma);
    vec3 outColor = c;

    if (uLutStyle == 1) {
        // 1. Cinema Teal & Orange (cool cyan shadows, warm amber highlights, filmic S-curve)
        outColor = sCurve(outColor, 0.35);
        vec3 tealTint = vec3(-0.08, 0.03, 0.10) * shadowW;
        vec3 orangeTint = vec3(0.11, 0.03, -0.09) * highW;
        // Keep skin tones natural in highlights
        float skinDamp = (uSkinToneProtect == 1) ? (1.0 - 0.55 * skinWeight) : 1.0;
        outColor = clamp(outColor + tealTint + orangeTint * skinDamp, 0.0, 1.0);
        float l = getLuma(outColor);
        outColor = clamp(mix(vec3(l), outColor, 1.08), 0.0, 1.0);
    } else if (uLutStyle == 2) {
        // 2. Warm Film (lifted warm blacks, golden midtones, creamy highlight roll-off)
        outColor = outColor * 0.94 + vec3(0.035, 0.025, 0.015);
        outColor *= vec3(1.06, 1.02, 0.91);
        outColor = sCurve(clamp(outColor, 0.0, 1.0), 0.22);
        float l = getLuma(outColor);
        outColor = clamp(mix(vec3(l), outColor, 0.93), 0.0, 1.0);
    } else if (uLutStyle == 3) {
        // 3. Clean Vlog (open crisp shadows, clean whites, subtle clarity and vibrance)
        outColor = clamp(outColor + 0.08 * shadowW * (1.0 - outColor), 0.0, 1.0);
        outColor = clamp((outColor - 0.5) * 1.06 + 0.5, 0.0, 1.0);
        outColor *= vec3(1.01, 1.01, 1.02);
        float l = getLuma(outColor);
        float boost = (uSkinToneProtect == 1) ? mix(1.12, 1.03, skinWeight) : 1.12;
        outColor = clamp(mix(vec3(l), outColor, boost), 0.0, 1.0);
    } else if (uLutStyle == 4) {
        // 4. Moody Dark (deep cinematic shadows, cool steel undertone, muted saturation)
        outColor = pow(max(outColor, vec3(0.0)), vec3(1.16));
        outColor = sCurve(outColor, 0.42);
        outColor += vec3(-0.04, 0.00, 0.05) * shadowW;
        float l = getLuma(outColor);
        outColor = clamp(mix(vec3(l), outColor, 0.78), 0.0, 1.0);
    } else if (uLutStyle == 5) {
        // 5. Vibrant HDR (expanded dynamic punch with highlight shoulder + skin-safe chroma)
        outColor = clamp(outColor + 0.14 * shadowW * (1.0 - outColor) - 0.09 * highW * outColor, 0.0, 1.0);
        outColor = sCurve(outColor, 0.30);
        float l = getLuma(outColor);
        float boost = (uSkinToneProtect == 1) ? mix(1.28, 1.06, skinWeight) : 1.28;
        outColor = clamp(mix(vec3(l), outColor, boost), 0.0, 1.0);
    } else if (uLutStyle == 6) {
        // 6. B&W Noir (high-contrast silver-gelatin monochrome)
        float mono = dot(outColor, vec3(0.28, 0.62, 0.10));
        vec3 bw = vec3(mono);
        bw = sCurve(bw, 0.68);
        bw = clamp((bw - 0.48) * 1.18 + 0.48, 0.0, 1.0);
        // Subtle cool silver split in shadows
        outColor = clamp(bw + vec3(-0.01, 0.0, 0.015) * shadowW, 0.0, 1.0);
    }

    return mix(c, clamp(outColor, 0.0, 1.0), clamp(uLutIntensity, 0.0, 1.0));
}

vec3 gradeColor(vec3 originalRgb, vec2 uv) {
    vec3 color = applySharpness(originalRgb, uv);

    vec3 linearRgb = pow(max(color, vec3(0.0)), vec3(2.2));
    linearRgb *= exp2(uExposure);
    if (uHdrToneSafe == 1 || uExposure > 0.05) {
        linearRgb = softShoulderRollOff(linearRgb);
    }
    color = pow(clamp(linearRgb, 0.0, 1.0), vec3(1.0 / 2.2));

    if (abs(uWarmth) > 0.001) {
        float origLuma = getLuma(color);
        vec3 wbGain = vec3(
            1.0 + uWarmth * 0.18,
            1.0 + uWarmth * 0.03,
            1.0 - uWarmth * 0.20
        );
        vec3 shifted = clamp(color * wbGain, 0.0, 1.0);
        float newLuma = max(getLuma(shifted), 0.0001);
        color = clamp(shifted * (origLuma / newLuma), 0.0, 1.0);
    }

    float luma = getLuma(color);
    float shadowMask = pow(1.0 - smoothstep(0.0, 0.58, luma), 1.5);
    float highlightMask = pow(smoothstep(0.42, 1.0, luma), 1.5);

    if (abs(uShadows) > 0.001) {
        float shadowDelta = uShadows * 0.38 * shadowMask;
        color = clamp(color + shadowDelta * (1.0 - color * 0.65), 0.0, 1.0);
    }
    if (abs(uHighlights) > 0.001) {
        float highlightDelta = uHighlights * 0.35 * highlightMask;
        color = clamp(color + highlightDelta * (0.35 + color * 0.65), 0.0, 1.0);
    }

    if (abs(uContrast - 1.0) > 0.001) {
        vec3 contrasted = (color - 0.5) * uContrast + 0.5;
        float edgeGuard = smoothstep(0.0, 0.08, luma) * (1.0 - smoothstep(0.92, 1.0, luma));
        color = clamp(mix(color, contrasted, mix(0.65, 1.0, edgeGuard)), 0.0, 1.0);
    }

    float skinWeight = (uSkinToneProtect == 1) ? computeSkinWeight(color) : 0.0;
    float maxChannel = max(color.r, max(color.g, color.b));
    float minChannel = min(color.r, min(color.g, color.b));
    float currentSat = (maxChannel > 0.0001) ? ((maxChannel - minChannel) / maxChannel) : 0.0;

    float satBoost = uSaturation - 1.0;
    float vibBoost = uVibrance * (1.0 - currentSat) * 0.85;

    if (uSkinToneProtect == 1) {
        float protection = 1.0 - 0.72 * skinWeight;
        if (satBoost > 0.0) satBoost *= protection;
        if (vibBoost > 0.0) vibBoost *= protection;
    }

    float finalSat = clamp(1.0 + satBoost + vibBoost, 0.0, 2.2);
    float finalLuma = getLuma(color);
    color = clamp(mix(vec3(finalLuma), color, finalSat), 0.0, 1.0);

    // Apply cinematic LUT look with intensity blending
    color = applyCinematicLut(color, skinWeight);

    return color;
}

void main() {
    vec4 src = $sampleFn(uTexSampler, vTexSamplingCoord);

    if (uBypass == 1) {
        $outVar = src;
        return;
    }

    if (uSplitEnabled == 1) {
        float distToSplit = abs(vTexSamplingCoord.x - uSplitPosition);
        if (distToSplit < max(uTexelSize.x * 1.5, 0.0024)) {
            $outVar = vec4(0.0, 0.90, 1.0, 1.0);
            return;
        }
        if (vTexSamplingCoord.x < uSplitPosition) {
            $outVar = src;
            return;
        }
    }

    vec3 graded = gradeColor(src.rgb, vTexSamplingCoord);
    $outVar = vec4(graded, src.a);
}
"""

    val FRAGMENT_SHADER_GLSL_300: String = buildString {
        appendLine("#version 300 es")
        appendLine("in vec2 vTexSamplingCoord;")
        appendLine("out vec4 fragColor;")
        append(buildFragmentBody(sampleFn = "texture", outVar = "fragColor"))
    }

    val FRAGMENT_SHADER_GLSL_100: String = buildString {
        appendLine("varying vec2 vTexSamplingCoord;")
        append(buildFragmentBody(sampleFn = "texture2D", outVar = "gl_FragColor"))
    }
}
