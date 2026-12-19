package tv.flow.game.gl.scene

/**
 * The food, credit circles and eggs: one signed-distance shape per kind, in radii of the food,
 * with a one-pixel soft edge from the screen derivative and an additive halo for the bloom.
 * The helpers of the fragment shader; `FoodMainGlsl` has its `main`. Kinds: 0 basic (its dots
 * in the free value), 1 evolution, 2 flower, 3 red travel cell, 4 blue travel cell,
 * 5 game-complete ball, 6 credit circle, 7 egg (its creature kind in the free value).
 */
internal object FoodGlsl {
    const val HELPERS = SceneGlsl.FRAGMENT_FLOAT + """
in vec2 vLocal;
flat in float vKind;
flat in float vExtra;
flat in vec2 vExtent;
uniform vec4 uPlane;
uniform float uTime;
out vec4 outColour;

const float TAU = 6.2831855f;

float distToSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-6f), 0.0f, 1.0f);
    return length(pa - ba * h);
}

/** An equilateral triangle of circumradius `r`, pointing up; negative inside. */
float triangle(vec2 p, float r) {
    const float k = 1.7320508f;
    p.x = abs(p.x) - r;
    p.y = p.y + r / k;
    if (p.x + k * p.y > 0.0f) p = vec2(p.x - k * p.y, -k * p.x - p.y) * 0.5f;
    p.x -= clamp(p.x, -2.0f * r, 0.0f);
    return -length(p) * sign(p.y);
}

/** Coverage of the inside of a distance field: a soft edge one pixel wide. */
float cover(float d, float px) {
    return 1.0f - smoothstep(-px * 0.5f, px * 0.5f, d);
}

/** Puts an opaque layer of `colour` with coverage `c` over the premultiplied `rgb`, `a`. */
void over(inout vec3 rgb, inout float a, float c, vec3 colour) {
    rgb = mix(rgb, colour, c);
    a = mix(a, 1.0f, c);
}

/** Soft light inside a body: darker at the centre of a sphere, light towards the rim, a brighter edge. */
vec3 sphere(vec3 tint, float r) {
    float body = 1.0f - 0.16f * smoothstep(0.35f, 1.0f, r);
    float rim = smoothstep(0.62f, 0.94f, r) * (1.0f - smoothstep(0.94f, 1.0f, r));
    return tint * (body + 0.22f * rim);
}
"""
}
