package tv.flow.game.gl.scene

/**
 * The round effects, each in radii of its instance and in its instance's colour: 0 an effect
 * ring that widens as it grows and fades, 1 a bubble, 2 a soft blob of light. The free value
 * is the ring's fade, or a bubble's age.
 */
internal object ParticleGlsl {
    const val FRAGMENT = SceneGlsl.FRAGMENT_FLOAT + SceneGlsl.PALETTE + """
in vec2 vLocal;
flat in float vKind;
flat in float vExtra;
flat in float vTurn;
uniform vec4 uPlane;
uniform vec4 uColour;
out vec4 outColour;

void main() {
    float kind = vKind;
    vec3 colour = palette(vTurn);
    float d = length(vLocal);
    float px = max(fwidth(d), 1e-5f);
    if (kind > 1.5f) {
        float g = exp(-d * d * 2.0f) * vExtra * uColour.a;
        outColour = vec4(colour * g * uPlane.w, 0.0f);
        return;
    }
    float fade = vExtra;
    float wide = (kind > 0.5f ? 0.7f : 0.75f + 1.5f * fade) * px;
    float ring = 1.0f - smoothstep(wide, wide + px, abs(d - 1.0f));
    float bubble = kind > 0.5f ? 1.0f : 0.0f;
    float alpha = mix(fade * sqrt(max(fade, 0.0f)), 0.5f * (1.0f - fade), bubble) * uColour.a;
    float halo = (1.0f - bubble) * exp(-abs(d - 1.0f) * 6.0f) * 0.35f * fade * uColour.a;
    // a bubble's highlight, up and to the left
    vec2 spot = vLocal - vec2(-0.6f, -0.6f);
    float shine = bubble * exp(-dot(spot, spot) * 9.0f) * 0.6f * (1.0f - fade) * uColour.a;
    outColour = vec4(
        (colour * ring * alpha + colour * halo + vec3(1.0f) * shine) * uPlane.w,
        ring * alpha * bubble * 0.6f * uPlane.w);
}
"""
}
