package tv.flow.game.gl

/**
 * The vertex shader of every full-screen pass: a strip of four corners in -1..1. The texture
 * coordinate has (0, 0) at the bottom left, as a texture has.
 */
internal const val QUAD_VERTEX = """#version 300 es
layout(location = 0) in vec2 aCorner;
out vec2 vUv;
void main() {
    vUv = aCorner * 0.5 + 0.5;
    gl_Position = vec4(aCorner, 0.0, 1.0);
}
"""

/**
 * The water: the campaign's colour as a vertical gradient, slow large waves of light drifting
 * through it, a fine caustic shimmer near the top, and soft light shafts from above.
 * Pixels are design pixels, y growing downwards from the top of the screen.
 */
internal const val WATER_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 outColor;

uniform vec2 uDesign;
uniform vec3 uTop;
uniform vec3 uBottom;
uniform float uTime;
uniform float uShimmer;
uniform float uShafts;

const float PI = 3.14159265;
const vec3 SKY = vec3(0.80, 0.95, 1.0);

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453);
}

void main() {
    vec2 px = vec2(vUv.x, 1.0 - vUv.y) * uDesign;
    float yn = px.y / uDesign.y;
    vec3 colour = mix(uTop, uBottom, yn);

    // Two octaves in cells 300 by 675 design pixels, drifting 8 left and 9 down each second.
    // After 300 seconds the drift is a whole number of cells, so uTime may wrap.
    vec2 q = (px + uTime * vec2(-8.0, 9.0)) / vec2(300.0, 675.0);
    float warp = noise(q * 0.5 + 37.0);
    float n = 0.65 * noise(q + warp * 0.9) + 0.35 * noise(q * 2.0 - warp * 0.5 + 5.0);
    colour *= 1.0 + (n - 0.5) * 0.12;

    if (uShimmer > 0.0) {
        // thin bright cell walls, bent by slower noise
        vec2 cell = px / vec2(46.0, 40.0);
        float a = noise(cell * 0.37 + uTime * 0.05);
        float b = noise(cell * 0.37 - uTime * 0.04 + 19.0);
        vec2 warped = cell + 1.9 * vec2(a, b);
        float walls = abs(sin(warped.x * PI) * sin(warped.y * PI));
        float fade = smoothstep(0.0, 0.10, yn) * (1.0 - smoothstep(0.30, 0.85, yn));
        colour += SKY * (pow(clamp(1.0 - walls, 0.0, 1.0), 9.0) * 0.08 * uShimmer * fade);
    }

    if (uShafts > 0.0) {
        // six wedges whose apex lies 360 pixels above the top; they are gone by 70 % of the height
        float below = px.y + 360.0;
        float fade = 1.0 - smoothstep(0.18 * uDesign.y, 0.70 * uDesign.y, px.y);
        float sum = 0.0;
        for (int i = 0; i < 6; i++) {
            float f = float(i);
            float h0 = hash11(f + 0.5);
            float h1 = hash11(f + 7.5);
            float h2 = hash11(f + 13.5);
            float h3 = hash11(f + 21.5);
            float tilt = (10.0 + 10.0 * h0) * (PI / 180.0) * (h1 < 0.5 ? -1.0 : 1.0);
            float slope = tan(tilt + sin(uTime * 0.2094 + f * 1.9) * 0.06);
            float axis = (0.08 + 0.84 * h2) * uDesign.x - slope * 360.0 + slope * px.y;
            float halfWidth = below * tan((4.5 + 4.0 * h3) * (PI / 180.0));
            float across = (px.x - axis) / halfWidth;
            float pulse = 0.55 + 0.45 * sin(uTime * (6.2832 * (12.0 + floor(h1 * 9.0)) / 300.0) + h0 * 6.2832);
            sum += exp(-2.5 * across * across) * pulse;
        }
        colour += SKY * (sum * 0.19 * fade * uShafts);
    }

    outColor = vec4(colour, 1.0);
}
"""

/** A plankton dot: an instanced quad in design pixels. `aDot` is x, y, the radius in design pixels, the opacity. */
internal const val DOT_VERTEX = """#version 300 es
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 aDot;
uniform vec2 uDesign;
uniform vec2 uTarget;
out vec2 vLocal;
out float vOpacity;
void main() {
    float density = uTarget.x / uDesign.x;
    vec2 centre = aDot.xy * density;
    vec2 extent = vec2(aDot.z * density * 2.0) / uTarget;
    vec2 clip = vec2(centre.x / uTarget.x * 2.0 - 1.0, 1.0 - centre.y / uTarget.y * 2.0);
    gl_Position = vec4(clip + aCorner * extent, 0.0, 1.0);
    vLocal = aCorner;
    vOpacity = aDot.w;
}
"""

/** The soft disc of a plankton dot: 0.55 at the centre, 0.25 at 60 % of the radius, nothing at the edge. */
internal const val DOT_FRAGMENT = """#version 300 es
precision mediump float;
in vec2 vLocal;
in float vOpacity;
uniform vec3 uTint;
out vec4 outColor;
void main() {
    float t = length(vLocal);
    float a = 0.25 + 0.30 * (1.0 - smoothstep(0.0, 0.6, t)) - 0.25 * smoothstep(0.6, 1.0, t);
    a *= vOpacity;
    outColor = vec4(uTint * a, a);
}
"""

/** Copies a texture, as it is, to the whole target. */
internal const val COPY_FRAGMENT = """#version 300 es
precision mediump float;
in vec2 vUv;
out vec4 outColor;
uniform sampler2D uSource;
void main() {
    outColor = texture(uSource, vUv);
}
"""
