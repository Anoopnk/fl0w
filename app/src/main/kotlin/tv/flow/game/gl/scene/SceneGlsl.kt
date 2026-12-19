package tv.flow.game.gl.scene

/**
 * The GLSL every scene shader starts from: the version line, and one vertex shader for an
 * instanced quad. Attribute 0 is the corner of the quad (0,0 / 1,0 / 0,1 / 1,1, the strip
 * order of `Gl.drawQuads`), attribute 1 the instance's place and attribute 2 its extent. The
 * transform is the engine's, as its placeholder painter uses it: `uPlane` scales world units to
 * design pixels, `uFrame` holds the design frame and the target's size, `uCamera` the camera.
 */
internal object SceneGlsl {
    const val VERSION = "#version 300 es\n"

    const val FRAGMENT_FLOAT = "precision highp float;\nprecision highp int;\n"

    /** How many floats an instance of a plain quad takes: two vec4. */
    const val QUAD_FLOATS = 8

    /**
     * An instanced quad. Attribute 1: (x, y, radius, kind) in world units; attribute 2:
     * (extent x, extent y) in radii, a rotation in radians, a free value. The fragment gets its
     * place in radii, rotated back, the kind and the free value uninterpolated.
     */
    const val QUAD_VERTEX = """
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 aPlace;
layout(location = 2) in vec4 aExtent;
uniform vec4 uPlane;
uniform vec4 uFrame;
uniform vec2 uCamera;
uniform float uTime;
out vec2 vLocal;
flat out float vKind;
flat out float vExtra;
flat out vec2 vExtent;
flat out float vTurn;

void main() {
    float c = cos(aExtent.z);
    float s = sin(aExtent.z);
    vec2 corner = (aCorner * 2.0f - 1.0f) * aExtent.xy * aPlace.z;
    vec2 world = vec2(corner.x * c - corner.y * s, corner.x * s + corner.y * c) + aPlace.xy;
    vec2 design = uFrame.xy * 0.5f + (world - uCamera) * uPlane.x + uPlane.yz;
    vec2 centre = design * (uFrame.z / uFrame.x) * 2.0f / uFrame.zw;
    gl_Position = vec4(centre.x - 1.0f, 1.0f - centre.y, 0.0f, 1.0f);
    vec2 back = vec2(corner.x * c + corner.y * s, -corner.x * s + corner.y * c) / max(aPlace.z, 0.001f);
    vLocal = back;
    vKind = aPlace.w;
    vExtra = aExtent.w;
    vExtent = aExtent.xy;
    vTurn = aExtent.z;
}
"""

    /**
     * The colours of the effects, as the Canvas renderer's tints: 0 white, 1 red, 2 blue,
     * 3 lit cyan, 4 yellow, 5 bubble, 6 warm, 7 gold, then the kinds' tints from 8: Snake,
     * Jelly Fish, Manta, Electric Eel, Predator.
     */
    const val PALETTE = """
vec3 palette(float index) {
    int k = int(index + 0.5f);
    if (k == 1) return vec3(1.0f, 0.298f, 0.267f);
    if (k == 2) return vec3(0.247f, 0.663f, 0.961f);
    if (k == 3) return vec3(0.812f, 0.953f, 1.0f);
    if (k == 4) return vec3(1.0f, 0.886f, 0.29f);
    if (k == 5) return vec3(0.847f, 0.941f, 0.941f);
    if (k == 6) return vec3(1.0f, 0.66f, 0.35f);
    if (k == 7) return vec3(1.0f, 0.827f, 0.415f);
    if (k == 8) return vec3(0.624f, 0.847f, 1.0f);
    if (k == 9) return vec3(1.0f, 0.690f, 0.784f);
    if (k == 10) return vec3(0.624f, 1.0f, 0.878f);
    if (k == 11) return vec3(0.949f, 1.0f, 0.541f);
    if (k == 12) return vec3(1.0f, 0.541f, 0.627f);
    return vec3(1.0f);
}
"""
}
