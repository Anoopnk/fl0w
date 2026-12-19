package tv.flow.game.gl

/** A separable Gaussian along `uStep`: the centre and three pairs of taps, each pair one bilinear read. */
internal const val BLUR_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 outColor;
uniform highp sampler2D uSource;
uniform vec2 uStep;
void main() {
    vec4 sum = texture(uSource, vUv) * 0.2270270270;
    sum += (texture(uSource, vUv + uStep * 1.3846153846) + texture(uSource, vUv - uStep * 1.3846153846)) * 0.3162162162;
    sum += (texture(uSource, vUv + uStep * 3.2307692308) + texture(uSource, vUv - uStep * 3.2307692308)) * 0.0702702703;
    outColor = sum;
}
"""

/**
 * The bright pass: what lies above 0.72, with a soft knee, written at half the size, where one
 * bilinear read averages four texels.
 */
internal const val BRIGHT_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 outColor;
uniform highp sampler2D uSource;
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
void main() {
    vec4 c = texture(uSource, vUv);
    float above = smoothstep(0.62, 0.82, dot(c.rgb, LUMA));
    outColor = vec4(c.rgb * above, 1.0);
}
"""

/** Puts a plane's blurred layer over the scene: its colour pushed towards the water colour, its own opacity kept. */
internal const val PLANE_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 outColor;
uniform highp sampler2D uLayer;
uniform vec3 uWater;
uniform float uTint;
void main() {
    vec4 layer = texture(uLayer, vUv);
    outColor = vec4(mix(layer.rgb, uWater * layer.a, uTint), layer.a);
}
"""

/**
 * The last pass: the bloom of three scales added to the scene, the filmic curve, the grade, the
 * vignette, the washes of the game's states, and the scaling to the screen.
 */
internal const val FINAL_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 outColor;
uniform highp sampler2D uScene;
uniform highp sampler2D uBloom0;
uniform highp sampler2D uBloom1;
uniform highp sampler2D uBloom2;
uniform vec3 uWater;
uniform float uAspect;
uniform float uHurt;
uniform vec4 uFlash;
uniform float uWhite;
uniform float uBlack;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const vec3 WHITE = vec3(1.0);

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec3 colour = texture(uScene, vUv).rgb;
    vec3 bloom = texture(uBloom0, vUv).rgb * 0.5 + texture(uBloom1, vUv).rgb * 0.35 + texture(uBloom2, vUv).rgb * 0.25;
    colour += bloom * 0.6;

    // filmic: straight to 0.8, then a shoulder that nears white without reaching it
    colour = min(colour, vec3(0.8)) + 0.2 * (WHITE - exp(-max(colour - 0.8, vec3(0.0)) * 5.0));

    // the grade: shadows towards the colour of the water, highlights towards warm white
    float luma = dot(colour, LUMA);
    colour = mix(colour, uWater, 0.15 * (1.0 - luma));
    colour = mix(colour, vec3(1.0, 0.96, 0.90), 0.08 * luma * luma);

    // the vignette: nothing in the middle, 0.45 at the corners
    vec2 q = (vUv - 0.5) * vec2(uAspect, 1.0);
    float corner = sqrt(uAspect * uAspect + 1.0) * 0.5;
    float vig = smoothstep(0.30 * corner, corner, length(q));
    colour *= 1.0 - 0.45 * vig * vig;

    // a red glow from the edges while the player is hurt
    colour += vec3(1.0, 0.16, 0.12) * (uHurt * vig);

    // a flash, the white of a finished campaign, the black that a screen comes out of
    colour = colour * (1.0 - uFlash.a) + uFlash.rgb;
    colour = mix(colour, WHITE, uWhite);
    colour *= 1.0 - uBlack;

    // dither, so that the dark water does not band
    colour += (hash21(gl_FragCoord.xy) - 0.5) / 255.0;
    outColor = vec4(colour, 1.0);
}
"""
