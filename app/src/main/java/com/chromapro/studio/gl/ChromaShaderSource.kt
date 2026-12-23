package com.chromapro.studio.gl

/**
 * OpenGL ES 3.0 (#version 300 es) Vertex & Fragment Shaders for CHROMA PRO.
 *
 * Zero CPU pixel-looping: all sharpening, EV exposure, soft-knee highlight roll-off,
 * white balance, shadows/highlights recovery, S-curve contrast, vibrance,
 * skin-tone protected saturation, and split-screen A/B compare execute per-fragment on the GPU.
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

    const val FRAGMENT_SHADER_GLSL_300: String = """#version 300 es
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

// Live preview compare uniforms (always 0 during export)
uniform int uSplitEnabled;       //  0 or 1
uniform float uSplitPosition;    //  0.0 .. 1.0
uniform int uBypass;             //  0 or 1

in vec2 vTexSamplingCoord;
out vec4 fragColor;

const vec3 LUMA_REC709 = vec3(0.2126, 0.7152, 0.0722);

float getLuma(vec3 rgb) {
    return dot(rgb, LUMA_REC709);
}

// Smooth ACES-inspired soft highlight roll-off to avoid harsh channel clipping
vec3 softShoulderRollOff(vec3 linearColor) {
    vec3 x = max(linearColor, vec3(0.0));
    // Only compress highlights smoothly above 0.85 so midtones stay transparent
    vec3 threshold = vec3(0.85);
    vec3 excess = max(x - threshold, vec3(0.0));
    vec3 compressed = threshold + (excess / (1.0 + excess * 1.45)) * 0.42;
    return mix(x, compressed, step(threshold, x));
}

// Continuous YCbCr + hue skin-tone weight in [0.0, 1.0]
float computeSkinWeight(vec3 srgb) {
    float r = srgb.r;
    float g = srgb.g;
    float b = srgb.b;

    // Rec.709 Cb/Cr in [0, 1]
    float cb = 0.5 - 0.114572 * r - 0.385428 * g + 0.500000 * b;
    float cr = 0.5 + 0.500000 * r - 0.454153 * g - 0.045847 * b;

    // Gaussian bell centered on natural skin chromaticity across diverse skin tones
    float dCb = (cb - 0.415) / 0.085;
    float dCr = (cr - 0.595) / 0.080;
    float chromaMatch = exp(-0.5 * (dCb * dCb + dCr * dCr));

    // Guard against near-achromatic grays and extreme dark/bright regions
    float maxC = max(r, max(g, b));
    float minC = min(r, min(g, b));
    float chroma = maxC - minC;
    float warmthGate = smoothstep(0.03, 0.14, r - b) * smoothstep(0.04, 0.16, chroma);
    float luma = getLuma(srgb);
    float lumaGate = smoothstep(0.05, 0.18, luma) * (1.0 - smoothstep(0.88, 0.99, luma));

    return clamp(chromaMatch * warmthGate * lumaGate, 0.0, 1.0);
}

// Luma-aware 5-tap unsharp mask with anti-halo clamping
vec3 applySharpness(vec3 centerRgb, vec2 uv) {
    if (uSharpness <= 0.001) {
        return centerRgb;
    }
    vec3 north = texture(uTexSampler, clamp(uv + vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
    vec3 south = texture(uTexSampler, clamp(uv - vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
    vec3 east  = texture(uTexSampler, clamp(uv + vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
    vec3 west  = texture(uTexSampler, clamp(uv - vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;

    vec3 blur = (north + south + east + west) * 0.25;
    float centerLuma = getLuma(centerRgb);
    float blurLuma = getLuma(blur);
    float detail = clamp(centerLuma - blurLuma, -0.14, 0.14);

    // Subtle luminance sharpening prevents color fringing
    return clamp(centerRgb + vec3(detail * uSharpness * 1.65), 0.0, 1.0);
}

vec3 gradeColor(vec3 originalRgb, vec2 uv) {
    // 1. Micro-contrast luma sharpening
    vec3 color = applySharpness(originalRgb, uv);

    // 2. Scene-referred exposure in approximate linear light with highlight safety
    vec3 linearRgb = pow(max(color, vec3(0.0)), vec3(2.2));
    linearRgb *= exp2(uExposure);
    if (uHdrToneSafe == 1 || uExposure > 0.05) {
        linearRgb = softShoulderRollOff(linearRgb);
    }
    color = pow(clamp(linearRgb, 0.0, 1.0), vec3(1.0 / 2.2));

    // 3. White balance warmth shift preserving luminance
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

    // 4. Shadows & Highlights recovery with smooth Hermite masks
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

    // 5. Contrast around perceptual mid-gray with gentle toe/shoulder protection
    if (abs(uContrast - 1.0) > 0.001) {
        vec3 contrasted = (color - 0.5) * uContrast + 0.5;
        // Blend softly near extremes to prevent harsh clipping
        float edgeGuard = smoothstep(0.0, 0.08, luma) * (1.0 - smoothstep(0.92, 1.0, luma));
        color = clamp(mix(color, contrasted, mix(0.65, 1.0, edgeGuard)), 0.0, 1.0);
    }

    // 6. Skin-tone protected Vibrance & Saturation
    float skinWeight = (uSkinToneProtect == 1) ? computeSkinWeight(color) : 0.0;
    float maxChannel = max(color.r, max(color.g, color.b));
    float minChannel = min(color.r, min(color.g, color.b));
    float currentSat = (maxChannel > 0.0001) ? ((maxChannel - minChannel) / maxChannel) : 0.0;

    float satBoost = uSaturation - 1.0;
    float vibBoost = uVibrance * (1.0 - currentSat) * 0.85;

    // Protect human skin from oversaturation while still allowing desaturation
    if (uSkinToneProtect == 1) {
        float protection = 1.0 - 0.72 * skinWeight;
        if (satBoost > 0.0) satBoost *= protection;
        if (vibBoost > 0.0) vibBoost *= protection;
    }

    float finalSat = clamp(1.0 + satBoost + vibBoost, 0.0, 2.2);
    float finalLuma = getLuma(color);
    color = clamp(mix(vec3(finalLuma), color, finalSat), 0.0, 1.0);

    return color;
}

void main() {
    vec4 src = texture(uTexSampler, vTexSamplingCoord);

    if (uBypass == 1) {
        fragColor = src;
        return;
    }

    if (uSplitEnabled == 1) {
        float distToSplit = abs(vTexSamplingCoord.x - uSplitPosition);
        // 2-pixel crisp studio divider line
        if (distToSplit < max(uTexelSize.x * 1.5, 0.0022)) {
            fragColor = vec4(0.0, 0.90, 1.0, 1.0);
            return;
        }
        if (vTexSamplingCoord.x < uSplitPosition) {
            fragColor = src;
            return;
        }
    }

    vec3 graded = gradeColor(src.rgb, vTexSamplingCoord);
    fragColor = vec4(graded, src.a);
}
"""
}
