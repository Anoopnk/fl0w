package tv.flow.game.gl.scene

/** The shaders of the creature field: the splat that fills it and the quad that shades the body from it. */
internal object FieldGlsl {
    /**
     * One kernel of the field, drawn additively. The place's radius is 1, so the fragment's
     * place is its offset from the kernel's centre in world units, turned back; the extent is
     * the kernel's support. A body kernel writes the falloff to red and to blue (its weight)
     * and a soft core to alpha (as wide, in e, as the free value says), a membrane to red only,
     * the mouth to green.
     */
    const val SPLAT = SceneGlsl.FRAGMENT_FLOAT + """
in vec2 vLocal;
flat in float vKind;
flat in float vExtra;
flat in vec2 vExtent;
out vec4 outColour;

void main() {
    float kind = vKind;
    if (kind == 2.0f) {
        // the open mouth: a wedge in front of the head, subtracted from the body when it is shaded
        vec2 q = vLocal - vec2(0.22f, 0.0f);
        float spread = 0.5f + 0.35f * vExtra;
        float side = (spread - abs(atan(q.y, q.x))) * max(length(q), 0.35f);
        float px = max(fwidth(vLocal.x), 1e-5f);
        float wedge = smoothstep(-px, px, side) * smoothstep(-px, px, q.x) * min(1.0f, vExtra * 8.0f);
        outColour = vec4(0.0f, wedge, 0.0f, 0.0f);
    } else if (kind == 3.0f) {
        // a round mouth that opens at the centre of a bell or a sphere
        float radius = 0.36f * (0.4f + 0.6f * vExtra);
        float px = max(fwidth(vLocal.x), 1e-5f);
        float spot = (1.0f - smoothstep(radius - px, radius + px, length(vLocal))) * min(1.0f, vExtra * 8.0f);
        outColour = vec4(0.0f, spot, 0.0f, 0.0f);
    } else {
        // the falloff: flat to 0.355 of the support, then down to 0; it crosses the body's
        // threshold at 0.6775, which is the kernel's visible edge
        float e = length(vLocal / vExtent);
        float k = 1.0f - smoothstep(0.355f, 1.0f, e);
        // a body kernel also leaves a soft core on its axis: the inner light of the body
        float core = 1.0f - smoothstep(0.0f, 0.62f * max(vExtra, 0.05f), e);
        if (kind < 0.5f) outColour = vec4(k, 0.0f, k, core);
        else outColour = vec4(k, 0.0f, 0.0f, 0.0f);
    }
}
"""
}
