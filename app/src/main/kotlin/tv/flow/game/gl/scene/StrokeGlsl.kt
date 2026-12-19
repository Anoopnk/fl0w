package tv.flow.game.gl.scene

/**
 * A stroke: a thin quad from a root along an angle, in design pixels wide. With a sway its tip
 * waves and tapers (the cilia); without, it is a streak with round ends. Place: root x, root y, length,
 * width in design pixels. Extent: angle, the phase of the wave (or a colour for particles),
 * the sway in radians at the tip, a free value.
 */
internal object StrokeGlsl {
    // QuadPass puts the version line first; a second one is a compile error.
    const val VERTEX = """
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 aPlace;
layout(location = 2) in vec4 aExtent;
uniform vec4 uPlane;
uniform vec4 uFrame;
uniform vec2 uCamera;
uniform float uTime;
out vec2 vPoint;
flat out float vHalf;
flat out vec2 vWidth;
flat out float vExtra;
flat out float vFree;

void main() {
    float t = aCorner.x;
    float across = aCorner.y * 2.0f - 1.0f;
    float span = aPlace.z;
    float half0 = aPlace.w * 0.5f / max(uPlane.x, 1e-4f);
    float hair = aExtent.z == 0.0f ? 0.0f : 1.0f;
    float sway = aExtent.z * sin(uTime + aExtent.y);
    float cap = (1.0f - hair) * half0;
    float along = t * (span + cap * 2.0f) - cap;
    vec2 dir = vec2(cos(aExtent.x + sway * t * t), sin(aExtent.x + sway * t * t));
    vec2 side = vec2(-dir.y, dir.x);
    // a hair bends: to first order its centre line turns by the sway along its length
    vec2 centre = aPlace.xy + dir * along + side * (sway * along * along / (2.0f * max(span, 1.0f)));
    float tip = mix(1.0f, 0.15f, hair);
    float hw = half0 * mix(1.0f, mix(1.0f, tip, t), hair);
    vec2 world = centre + side * across * hw;
    vec2 design = uFrame.xy * 0.5f + (world - uCamera) * uPlane.x + uPlane.yz;
    vec2 clip = design * (uFrame.z / uFrame.x) * 2.0f / uFrame.zw;
    gl_Position = vec4(clip.x - 1.0f, 1.0f - clip.y, 0.0f, 1.0f);
    vPoint = vec2(along - span * 0.5f, across * hw);
    vHalf = span * 0.5f;
    vWidth = vec2(half0, half0 * tip);
    vExtra = aExtent.y;
    vFree = aExtent.w;
}
"""

    /** `uColour` is the stroke's colour and brightness; with `uPick` a particle's own colour and fade count instead. */
    const val FRAGMENT = SceneGlsl.FRAGMENT_FLOAT + SceneGlsl.PALETTE + """
in vec2 vPoint;
flat in float vHalf;
flat in vec2 vWidth;
flat in float vExtra;
flat in float vFree;
uniform vec4 uPlane;
uniform vec4 uColour;
uniform float uPick;
out vec4 outColour;

void main() {
    float t = clamp((vPoint.x + vHalf) / max(2.0f * vHalf, 1e-4f), 0.0f, 1.0f);
    float hw = mix(vWidth.x, vWidth.y, t);
    float end = max(abs(vPoint.x) - vHalf, 0.0f);
    float d = length(vec2(end, vPoint.y)) - hw;
    float px = max(fwidth(d), 1e-5f);
    float cov = 1.0f - smoothstep(-px * 0.5f, px * 0.5f, d);
    float reach = max(hw * 1.6f, 0.75f / max(uPlane.x, 1e-4f));
    float glow = exp(-max(d, 0.0f) / reach) * (1.0f - cov);
    vec3 colour = mix(uColour.rgb, palette(vExtra), uPick);
    float bright = uColour.a * mix(1.0f, vFree, uPick);
    float a = cov * bright;
    outColour = vec4((colour * a + colour * glow * bright * 0.45f) * uPlane.w, a * uPlane.w);
}
"""
}
