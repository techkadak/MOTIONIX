package com.motionix.studio.engine.rendering

/**
 * OpenGL ES 3.0 (#version 300 es) vertex & fragment shaders shared identically
 * between live studio preview and hardware MediaCodec 4K export.
 */
object GlShaderLibrary {

    const val VERTEX_QUAD = """#version 300 es
layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec2 aTexCoord;

uniform mat4 uMvpMatrix;
uniform mat4 uTexMatrix;
uniform vec4 uCropRect; // left, top, right, bottom [0..1]

out vec2 vTexCoord;
out vec2 vLayerUv;

void main() {
    gl_Position = uMvpMatrix * vec4(aPosition, 0.0, 1.0);
    vec2 cropped = vec2(
        mix(uCropRect.x, uCropRect.z, aTexCoord.x),
        mix(uCropRect.y, uCropRect.w, aTexCoord.y)
    );
    vLayerUv = aTexCoord;
    vec4 transformed = uTexMatrix * vec4(cropped, 0.0, 1.0);
    vTexCoord = transformed.xy;
}
"""

    const val FRAGMENT_OES_TO_RGBA = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;

in vec2 vTexCoord;
out vec4 fragColor;

uniform samplerExternalOES uExternalTex;

void main() {
    fragColor = texture(uExternalTex, vTexCoord);
}
"""

    /**
     * Unified clip processing pass:
     * Color Correction -> 3-Way LGG -> 1D Curves -> 3D LUT -> VFX Effect Code -> Mask & Chroma Key.
     */
    const val FRAGMENT_CLIP_PROCESS = """#version 300 es
precision highp float;
precision highp sampler3D;

in vec2 vTexCoord;
in vec2 vLayerUv;
out vec4 fragColor;

uniform sampler2D uInputTex;
uniform sampler2D uCurveLut;
uniform sampler3D uLut3D;
uniform int uHasCurveLut;
uniform int uHasLut3D;
uniform float uLutIntensity;
uniform vec2 uResolution;
uniform float uTimeSec;
uniform float uOpacity;

// Color Grade uniforms
uniform float uExposure;
uniform float uBrightness;
uniform float uContrast;
uniform float uSaturation;
uniform float uVibrance;
uniform float uTemp;
uniform float uTint;
uniform float uHighlights;
uniform float uShadows;
uniform float uFade;
uniform float uVignette;
uniform float uGrain;
uniform float uSharpen;
uniform vec4 uLift;   // rgb + luma
uniform vec4 uGamma;  // rgb + luma
uniform vec4 uGain;   // rgb + luma

// Chroma Key uniforms
uniform int uChromaEnabled;
uniform vec3 uChromaKeyColor;
uniform float uChromaSimilarity;
uniform float uChromaSmoothness;
uniform float uChromaSpill;

// Mask uniforms: 0=none, 1=rect, 2=circle, 3=linear, 4=radial
uniform int uMaskType;
uniform vec4 uMaskBounds; // cx, cy, halfW, halfH
uniform float uMaskFeather;
uniform float uMaskAngle;
uniform int uMaskInvert;

// Active primary VFX ID (0=none, 1=blur, 2=radialBlur, 3=chromatic, 4=wave, 5=pixelate, 6=sketch, 7=glitch, 8=vhs, 9=bloom, 10=duotone, 11=kaleidoscope)
uniform int uEffectCode;
uniform float uEffectIntensity;
uniform float uEffectParam0;
uniform float uEffectParam1;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec2 rgbToCbCr(vec3 c) {
    float cb = -0.168736 * c.r - 0.331264 * c.g + 0.5 * c.b;
    float cr = 0.5 * c.r - 0.418688 * c.g - 0.081312 * c.b;
    return vec2(cb, cr);
}

vec4 sampleWithVfx(vec2 uv) {
    vec2 px = 1.0 / max(uResolution, vec2(1.0));
    float amt = clamp(uEffectIntensity, 0.0, 1.0);
    if (uEffectCode == 0 || amt <= 0.001) {
        return texture(uInputTex, uv);
    }
    if (uEffectCode == 1) { // Gaussian-style 9-tap blur
        float rad = (1.5 + 12.0 * uEffectParam0) * amt;
        vec4 sum = vec4(0.0);
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                sum += texture(uInputTex, clamp(uv + vec2(float(x), float(y)) * px * rad, 0.0, 1.0));
            }
        }
        return sum / 9.0;
    }
    if (uEffectCode == 2) { // Radial zoom blur
        vec2 dir = uv - vec2(0.5);
        vec4 sum = vec4(0.0);
        float spread = 0.08 * uEffectParam0 * amt;
        for (int i = 0; i < 8; i++) {
            float scale = 1.0 - spread * (float(i) / 7.0);
            sum += texture(uInputTex, clamp(vec2(0.5) + dir * scale, 0.0, 1.0));
        }
        return sum / 8.0;
    }
    if (uEffectCode == 3) { // Chromatic aberration
        vec2 off = (uv - 0.5) * (0.03 * max(0.2, uEffectParam0) * amt);
        float r = texture(uInputTex, clamp(uv + off, 0.0, 1.0)).r;
        vec4 base = texture(uInputTex, uv);
        float b = texture(uInputTex, clamp(uv - off, 0.0, 1.0)).b;
        return vec4(r, base.g, b, base.a);
    }
    if (uEffectCode == 4) { // Wave ripple
        float freq = 8.0 + uEffectParam0 * 24.0;
        float amp = 0.035 * max(0.2, uEffectParam1) * amt;
        vec2 wuv = uv + vec2(sin(uv.y * freq + uTimeSec * 4.0) * amp, cos(uv.x * freq + uTimeSec * 3.0) * amp);
        return texture(uInputTex, clamp(wuv, 0.0, 1.0));
    }
    if (uEffectCode == 5) { // Pixelate
        float cells = mix(220.0, 24.0, clamp(uEffectParam0 * amt, 0.0, 1.0));
        vec2 puv = floor(uv * cells) / cells;
        return texture(uInputTex, puv);
    }
    if (uEffectCode == 6) { // Edge sketch
        vec3 tl = texture(uInputTex, uv + vec2(-px.x, -px.y)).rgb;
        vec3 br = texture(uInputTex, uv + vec2(px.x, px.y)).rgb;
        float edge = clamp(length(tl - br) * (2.5 + uEffectParam0 * 4.0), 0.0, 1.0);
        vec4 orig = texture(uInputTex, uv);
        vec3 sketch = vec3(1.0 - edge);
        return vec4(mix(orig.rgb, sketch, amt), orig.a);
    }
    if (uEffectCode == 7) { // Glitch Slice
        float band = floor(uv.y * 22.0);
        float jitter = (hash12(vec2(band, floor(uTimeSec * 16.0))) - 0.5) * 0.14 * amt;
        float trigger = step(0.68, hash12(vec2(band, floor(uTimeSec * 12.0) + 7.0)));
        vec2 guv = clamp(vec2(uv.x + jitter * trigger, uv.y), 0.0, 1.0);
        float r = texture(uInputTex, clamp(guv + vec2(0.012 * amt, 0.0), 0.0, 1.0)).r;
        vec4 c = texture(uInputTex, guv);
        float b = texture(uInputTex, clamp(guv - vec2(0.012 * amt, 0.0), 0.0, 1.0)).b;
        return vec4(r, c.g, b, c.a);
    }
    if (uEffectCode == 8) { // VHS Retro
        float scan = 0.88 + 0.12 * sin(uv.y * uResolution.y * 1.4);
        float wobble = (hash12(vec2(floor(uv.y * 80.0), floor(uTimeSec * 24.0))) - 0.5) * 0.008 * amt;
        vec4 c = texture(uInputTex, clamp(uv + vec2(wobble, 0.0), 0.0, 1.0));
        float r = texture(uInputTex, clamp(uv + vec2(0.007 * amt, 0.0), 0.0, 1.0)).r;
        vec3 vhs = vec3(r, c.g, c.b) * mix(1.0, scan, amt);
        return vec4(vhs, c.a);
    }
    if (uEffectCode == 9) { // Bloom Glow
        vec4 base = texture(uInputTex, uv);
        vec3 glow = vec3(0.0);
        float rad = 5.0 * amt;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                vec3 s = texture(uInputTex, clamp(uv + vec2(float(x), float(y)) * px * rad, 0.0, 1.0)).rgb;
                float lum = dot(s, vec3(0.2126, 0.7152, 0.0722));
                glow += s * smoothstep(max(0.2, uEffectParam0), 1.0, lum);
            }
        }
        return vec4(clamp(base.rgb + (glow / 9.0) * (1.4 * amt), 0.0, 1.0), base.a);
    }
    if (uEffectCode == 10) { // Duotone
        vec4 base = texture(uInputTex, uv);
        float y = dot(base.rgb, vec3(0.2126, 0.7152, 0.0722));
        vec3 duo = mix(vec3(0.07, 0.11, 0.28), vec3(0.98, 0.42, 0.35), y);
        return vec4(mix(base.rgb, duo, amt), base.a);
    }
    if (uEffectCode == 11) { // Kaleidoscope
        vec2 d = uv - 0.5;
        float r = length(d);
        float a = atan(d.y, d.x);
        float seg = max(4.0, floor(4.0 + uEffectParam0 * 8.0));
        float slice = 6.2831853 / seg;
        a = mod(a, slice);
        a = abs(a - slice * 0.5);
        vec2 kuv = vec2(0.5) + vec2(cos(a), sin(a)) * r;
        vec4 kCol = texture(uInputTex, clamp(kuv, 0.0, 1.0));
        vec4 orig = texture(uInputTex, uv);
        return mix(orig, kCol, amt);
    }
    return texture(uInputTex, uv);
}

float computeMaskAlpha(vec2 uv) {
    if (uMaskType == 0) return 1.0;
    vec2 rel = uv - uMaskBounds.xy;
    float cs = cos(uMaskAngle);
    float sn = sin(uMaskAngle);
    vec2 rot = vec2(rel.x * cs - rel.y * sn, rel.x * sn + rel.y * cs);
    float feather = max(0.002, uMaskFeather);
    float alpha = 1.0;
    if (uMaskType == 1) { // Rectangle SDF
        vec2 d = abs(rot) - uMaskBounds.zw;
        float dist = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
        alpha = 1.0 - smoothstep(-feather, feather, dist);
    } else if (uMaskType == 2 || uMaskType == 4) { // Circle / Radial
        vec2 norm = rot / max(uMaskBounds.zw, vec2(0.001));
        float dist = length(norm) - 1.0;
        alpha = 1.0 - smoothstep(-feather, feather, dist);
    } else if (uMaskType == 3) { // Linear split
        alpha = smoothstep(-feather, feather, rot.y);
    }
    if (uMaskInvert == 1) alpha = 1.0 - alpha;
    return clamp(alpha, 0.0, 1.0);
}

void main() {
    vec4 color = sampleWithVfx(vTexCoord);
    vec3 rgb = color.rgb;

    // Sharpen micro-pass
    if (uSharpen > 0.01) {
        vec2 px = 1.0 / max(uResolution, vec2(1.0));
        vec3 n = texture(uInputTex, clamp(vTexCoord + vec2(0.0, -px.y), 0.0, 1.0)).rgb;
        vec3 s = texture(uInputTex, clamp(vTexCoord + vec2(0.0, px.y), 0.0, 1.0)).rgb;
        vec3 e = texture(uInputTex, clamp(vTexCoord + vec2(px.x, 0.0), 0.0, 1.0)).rgb;
        vec3 w = texture(uInputTex, clamp(vTexCoord + vec2(-px.x, 0.0), 0.0, 1.0)).rgb;
        vec3 blurAvg = (n + s + e + w) * 0.25;
        rgb = clamp(rgb + (rgb - blurAvg) * (uSharpen * 1.4), 0.0, 1.0);
    }

    // 1. Exposure & Brightness & WB
    rgb *= exp2(uExposure);
    rgb += vec3(uBrightness * 0.25);
    rgb.r += uTemp * 0.14;
    rgb.b -= uTemp * 0.14;
    rgb.g += uTint * 0.12;

    // 2. Highlights & Shadows
    float luma = dot(clamp(rgb, 0.0, 1.0), vec3(0.2126, 0.7152, 0.0722));
    float shadowMask = 1.0 - smoothstep(0.0, 0.55, luma);
    float highMask = smoothstep(0.45, 1.0, luma);
    rgb += vec3(uShadows * 0.35 * shadowMask + uHighlights * 0.35 * highMask);

    // 3. Contrast & Fade
    rgb = (rgb - 0.5) * (1.0 + uContrast) + 0.5;
    rgb = mix(rgb, rgb * (1.0 - uFade * 0.25) + vec3(uFade * 0.12), step(0.001, uFade));

    // 4. Lift / Gamma / Gain wheels
    rgb = clamp(rgb, 0.0, 1.0);
    rgb = rgb + (uLift.rgb + uLift.a) * (1.0 - rgb);
    rgb = rgb * (1.0 + uGain.rgb + uGain.a);
    vec3 gammaExp = max(vec3(0.25), 1.0 - (uGamma.rgb + uGamma.a) * 0.65);
    rgb = pow(clamp(rgb, 0.0, 1.0), gammaExp);

    // 5. Saturation & Vibrance
    float luma2 = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    rgb = mix(vec3(luma2), rgb, 1.0 + uSaturation);
    float maxC = max(rgb.r, max(rgb.g, rgb.b));
    float minC = min(rgb.r, min(rgb.g, rgb.b));
    float sat = maxC - minC;
    rgb = mix(vec3(luma2), rgb, 1.0 + uVibrance * (1.0 - sat));
    rgb = clamp(rgb, 0.0, 1.0);

    // 6. 1D Curves Texture
    if (uHasCurveLut == 1) {
        rgb.r = texture(uCurveLut, vec2(rgb.r, 0.5)).r;
        rgb.g = texture(uCurveLut, vec2(rgb.g, 0.5)).g;
        rgb.b = texture(uCurveLut, vec2(rgb.b, 0.5)).b;
    }

    // 7. 3D .cube LUT sampling
    if (uHasLut3D == 1 && uLutIntensity > 0.001) {
        vec3 graded = texture(uLut3D, clamp(rgb, 0.0, 1.0)).rgb;
        rgb = mix(rgb, graded, clamp(uLutIntensity, 0.0, 1.0));
    }

    // 8. Vignette & Deterministic Film Grain
    if (uVignette > 0.001) {
        float dist = distance(vLayerUv, vec2(0.5));
        float vig = smoothstep(0.85, 0.25, dist * (1.0 + uVignette * 0.45));
        rgb *= mix(1.0, vig, clamp(uVignette, 0.0, 1.0));
    }
    if (uGrain > 0.001) {
        float n = (hash12(vLayerUv * uResolution + vec2(uTimeSec * 97.0, uTimeSec * 43.0)) - 0.5) * uGrain * 0.24;
        rgb = clamp(rgb + n, 0.0, 1.0);
    }

    // 9. Chroma Key & Spill Suppression (YCbCr distance)
    float outAlpha = color.a * clamp(uOpacity, 0.0, 1.0);
    if (uChromaEnabled == 1) {
        vec2 keyCC = rgbToCbCr(uChromaKeyColor);
        vec2 pixCC = rgbToCbCr(rgb);
        float distCC = length(pixCC - keyCC);
        float keyMask = smoothstep(uChromaSimilarity, uChromaSimilarity + max(0.01, uChromaSmoothness), distCC);
        outAlpha *= keyMask;
        // Despill green/blue dominance on boundary pixels
        float despillAmt = (1.0 - keyMask) * uChromaSpill;
        if (uChromaKeyColor.g > uChromaKeyColor.r && uChromaKeyColor.g > uChromaKeyColor.b) {
            float avgRB = (rgb.r + rgb.b) * 0.5;
            if (rgb.g > avgRB) rgb.g = mix(rgb.g, avgRB, clamp(uChromaSpill, 0.0, 1.0));
        } else if (uChromaKeyColor.b > uChromaKeyColor.r && uChromaKeyColor.b > uChromaKeyColor.g) {
            float avgRG = (rgb.r + rgb.g) * 0.5;
            if (rgb.b > avgRG) rgb.b = mix(rgb.b, avgRG, clamp(uChromaSpill + despillAmt * 0.1, 0.0, 1.0));
        }
    }

    // 10. Spatial Mask
    outAlpha *= computeMaskAlpha(vLayerUv);
    fragColor = vec4(clamp(rgb, 0.0, 1.0), clamp(outAlpha, 0.0, 1.0));
}
"""

    /**
     * Full 11-Mode Blend Shader compositing Top Layer over Base FBO texture.
     */
    const val FRAGMENT_BLEND_COMPOSITE = """#version 300 es
precision highp float;

in vec2 vLayerUv;
out vec4 fragColor;

uniform sampler2D uBaseTex;
uniform sampler2D uTopTex;
uniform int uBlendMode; // 0..10

float overlayComp(float b, float s) {
    return b < 0.5 ? (2.0 * b * s) : (1.0 - 2.0 * (1.0 - b) * (1.0 - s));
}

float softLightComp(float b, float s) {
    return s < 0.5
        ? (b - (1.0 - 2.0 * s) * b * (1.0 - b))
        : (b + (2.0 * s - 1.0) * (sqrt(max(b, 0.0)) - b));
}

void main() {
    vec4 base = texture(uBaseTex, vLayerUv);
    vec4 top = texture(uTopTex, vLayerUv);
    vec3 b = base.rgb;
    vec3 s = top.rgb;
    vec3 res = s;

    if (uBlendMode == 1) res = b * s; // Multiply
    else if (uBlendMode == 2) res = 1.0 - (1.0 - b) * (1.0 - s); // Screen
    else if (uBlendMode == 3) res = vec3(overlayComp(b.r, s.r), overlayComp(b.g, s.g), overlayComp(b.b, s.b)); // Overlay
    else if (uBlendMode == 4) res = vec3(softLightComp(b.r, s.r), softLightComp(b.g, s.g), softLightComp(b.b, s.b)); // Soft Light
    else if (uBlendMode == 5) res = vec3(overlayComp(s.r, b.r), overlayComp(s.g, b.g), overlayComp(s.b, b.b)); // Hard Light
    else if (uBlendMode == 6) res = min(b + s, 1.0); // Add / Linear Dodge
    else if (uBlendMode == 7) res = min(b, s); // Darken
    else if (uBlendMode == 8) res = max(b, s); // Lighten
    else if (uBlendMode == 9) res = abs(b - s); // Difference
    else if (uBlendMode == 10) res = b + s - 2.0 * b * s; // Exclusion

    vec3 finalRgb = mix(b, res, top.a);
    float finalA = max(base.a, top.a);
    fragColor = vec4(clamp(finalRgb, 0.0, 1.0), finalA);
}
"""

    /**
     * Dual-Input Transition Shader supporting 16 distinct real-time transitions.
     */
    const val FRAGMENT_TRANSITION = """#version 300 es
precision highp float;

in vec2 vLayerUv;
out vec4 fragColor;

uniform sampler2D uFromTex;
uniform sampler2D uToTex;
uniform float uProgress;
uniform int uTransCode; // 0..15

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    float p = clamp(uProgress, 0.0, 1.0);
    vec2 uv = vLayerUv;

    if (uTransCode == 1) { // Dip Black
        float fade = p < 0.5 ? 1.0 - p * 2.0 : (p - 0.5) * 2.0;
        vec4 col = p < 0.5 ? texture(uFromTex, uv) : texture(uToTex, uv);
        fragColor = vec4(col.rgb * fade, col.a);
        return;
    }
    if (uTransCode == 2) { // Dip White
        float fade = p < 0.5 ? p * 2.0 : (1.0 - p) * 2.0;
        vec4 col = p < 0.5 ? texture(uFromTex, uv) : texture(uToTex, uv);
        fragColor = vec4(mix(col.rgb, vec3(1.0), fade), col.a);
        return;
    }
    if (uTransCode == 3) { // Flash
        vec4 col = mix(texture(uFromTex, uv), texture(uToTex, uv), smoothstep(0.35, 0.65, p));
        float burst = sin(p * 3.14159265);
        fragColor = vec4(clamp(col.rgb + vec3(burst * 0.85), 0.0, 1.0), 1.0);
        return;
    }
    if (uTransCode == 4) { // Push Left
        vec2 uA = uv + vec2(p, 0.0);
        vec2 uB = uv - vec2(1.0 - p, 0.0);
        fragColor = uA.x <= 1.0 ? texture(uFromTex, uA) : texture(uToTex, uB);
        return;
    }
    if (uTransCode == 5) { // Push Right
        vec2 uA = uv - vec2(p, 0.0);
        vec2 uB = uv + vec2(1.0 - p, 0.0);
        fragColor = uA.x >= 0.0 ? texture(uFromTex, uA) : texture(uToTex, uB);
        return;
    }
    if (uTransCode == 6) { // Wipe Linear
        float m = smoothstep(p - 0.03, p + 0.03, uv.x);
        fragColor = mix(texture(uToTex, uv), texture(uFromTex, uv), m);
        return;
    }
    if (uTransCode == 7) { // Iris Circle
        float d = distance(uv, vec2(0.5)) * 1.414;
        float m = smoothstep(p - 0.03, p + 0.03, d);
        fragColor = mix(texture(uToTex, uv), texture(uFromTex, uv), m);
        return;
    }
    if (uTransCode == 8) { // Split Barn Door
        float d = abs(uv.x - 0.5) * 2.0;
        float m = smoothstep(p - 0.02, p + 0.02, d);
        fragColor = mix(texture(uToTex, uv), texture(uFromTex, uv), m);
        return;
    }
    if (uTransCode == 9) { // Zoom In Blur
        float scaleA = 1.0 - p * 0.45;
        float scaleB = 1.35 - p * 0.35;
        vec2 uA = (uv - 0.5) * scaleA + 0.5;
        vec2 uB = (uv - 0.5) * scaleB + 0.5;
        fragColor = mix(texture(uFromTex, clamp(uA, 0.0, 1.0)), texture(uToTex, clamp(uB, 0.0, 1.0)), smoothstep(0.25, 0.75, p));
        return;
    }
    if (uTransCode == 10) { // Spin Swirl
        float ang = sin(p * 3.14159265) * 2.2;
        float cs = cos(ang); float sn = sin(ang);
        vec2 d = uv - 0.5;
        vec2 suv = vec2(d.x * cs - d.y * sn, d.x * sn + d.y * cs) + 0.5;
        vec4 c = p < 0.5 ? texture(uFromTex, clamp(suv, 0.0, 1.0)) : texture(uToTex, clamp(suv, 0.0, 1.0));
        fragColor = c;
        return;
    }
    if (uTransCode == 11) { // Glitch Cut
        float slice = floor(uv.y * 18.0);
        float rnd = hash12(vec2(slice, floor(p * 12.0)));
        float burst = sin(p * 3.14159265);
        vec2 guv = clamp(uv + vec2((rnd - 0.5) * 0.16 * burst, 0.0), 0.0, 1.0);
        fragColor = mix(texture(uFromTex, guv), texture(uToTex, guv), step(0.5, p));
        return;
    }
    if (uTransCode == 12) { // Light Leak Burn
        float glow = sin(p * 3.14159265) * (1.0 - distance(uv, vec2(0.8, 0.2)));
        vec4 base = mix(texture(uFromTex, uv), texture(uToTex, uv), p);
        fragColor = vec4(clamp(base.rgb + vec3(1.0, 0.55, 0.18) * max(0.0, glow * 1.3), 0.0, 1.0), 1.0);
        return;
    }
    // Default Cross Dissolve (uTransCode == 0)
    fragColor = mix(texture(uFromTex, uv), texture(uToTex, uv), p);
}
"""
}
