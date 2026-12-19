package tv.flow.game.gl.scene

/**
 * The small round things on a body, each an exact shape in radii of its instance: 0 a nucleus,
 * 1 a stored food dot, 2 a lit health circle, 3 a lost one, 4 the light of food travelling,
 * 5 an Electric Eel's spot. Light is added, shapes are laid over.
 */
internal object DetailGlsl {
    const val FRAGMENT = SceneGlsl.FRAGMENT_FLOAT + """
in vec2 vLocal;
flat in float vKind;
flat in float vExtra;
uniform vec4 uPlane;
uniform vec4 uColour;
uniform float uAlpha;
uniform float uTime;
out vec4 outColour;

void over(inout vec3 rgb, inout float a, float c, vec3 colour) {
    rgb = mix(rgb, colour, c);
    a = mix(a, 1.0f, c);
}

void main() {
    float d = length(vLocal);
    float px = max(fwidth(d), 1e-5f);
    int kind = int(vKind + 0.5f);
    vec3 rgb = vec3(0.0f);
    float a = 0.0f;

    if (kind == 0) {
        // a nucleus: a bright core in a lighter body colour, a fine dark ring, a soft halo
        float core = 1.0f - smoothstep(0.12f, 0.12f + px, d);
        float ring = 1.0f - smoothstep(max(0.025f, px * 0.5f), max(0.025f, px * 0.5f) + px, abs(d - 0.21f));
        rgb += mix(uColour.rgb, vec3(1.0f), 0.75f) * (0.22f + 0.2f * vExtra) * (1.0f - smoothstep(0.1f, 0.75f, d));
        over(rgb, a, core, vec3(1.0f));
        over(rgb, a, ring * 0.3f, vec3(0.0f, 0.05f, 0.1f));
    } else if (kind == 1) {
        // stored food: a glowing white point
        rgb += vec3(1.0f, 0.97f, 0.9f) * 0.55f * exp(-d * d * 2.5f);
        over(rgb, a, 1.0f - smoothstep(0.5f, 0.5f + px, d), vec3(1.0f));
    } else if (kind == 2) {
        // a lit health circle: a bright ring on a soft halo that breathes
        vec3 lit = vec3(0.812f, 0.953f, 1.0f);
        float breath = 0.85f + 0.15f * sin(uTime * 2.6f + vExtra);
        rgb += lit * 0.5f * breath * exp(-d * d * 1.3f);
        rgb += vec3(1.0f) * 0.35f * exp(-d * d * 6.0f);
        over(rgb, a, 1.0f - smoothstep(max(0.1f, px * 0.5f), max(0.1f, px * 0.5f) + px, abs(d - 1.0f)), lit);
    } else if (kind == 3) {
        // a lost health circle: a faint dark ring
        float w = max(0.09f, px * 0.5f);
        over(rgb, a, (1.0f - smoothstep(w, w + px, abs(d - 1.0f))) * 0.5f, vec3(0.2f, 0.27f, 0.34f));
    } else if (kind == 4) {
        // the light of food travelling down the body: warm, gold when it is evolution food
        vec3 warm = mix(vec3(1.0f, 0.66f, 0.35f), vec3(1.0f, 0.83f, 0.42f), vExtra);
        rgb += warm * 0.8f * exp(-d * d * 3.0f);
        over(rgb, a, (1.0f - smoothstep(0.0f, 0.3f, d)) * 0.75f, vec3(1.0f, 0.96f, 0.88f));
    } else {
        // an Electric Eel's spot: lit, a yellow lamp with a glow; spent, a dim disc
        if (vExtra > 0.5f) {
            rgb += vec3(1.0f, 0.886f, 0.29f) * 0.6f * exp(-d * d * 1.8f);
            over(rgb, a, 1.0f - smoothstep(0.72f - px, 0.72f + px, d), vec3(1.0f, 0.886f, 0.29f));
        } else {
            over(rgb, a, (1.0f - smoothstep(0.72f - px, 0.72f + px, d)) * 0.5f, vec3(0.27f, 0.33f, 0.4f));
        }
    }
    // an Electric Eel's spots stay clear while it is cloaked
    float own = kind == 5 ? 1.0f : uAlpha;
    float alpha = a * own * uPlane.w;
    outColour = vec4(rgb * own * uPlane.w, alpha);
}
"""
}
