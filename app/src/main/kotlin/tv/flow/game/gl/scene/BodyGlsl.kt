package tv.flow.game.gl.scene

/** The shading pass of a creature: one quad over its box reads its field and lights the body. */
internal object BodyGlsl {
    const val FRAGMENT = SceneGlsl.FRAGMENT_FLOAT + """
in vec2 vLocal;
uniform highp sampler2D uField;
uniform vec4 uMap;
uniform vec4 uBox;
uniform vec2 uScale;
uniform vec4 uColour;
uniform vec4 uLook;
uniform vec3 uWater;
out vec4 outColour;

/** The body's field at a place of the field's texture: what is left after the mouth. */
float body(vec2 at) {
    vec4 s = texture(uField, at);
    return s.r - s.g;
}

void main() {
    vec2 uv = (uBox.xy + vLocal) * uMap.xy + uMap.zw;
    vec4 c = texture(uField, uv);
    float f = c.r - c.g;
    float px = max(fwidth(f), 1e-5f);
    float cov = smoothstep(-px * 0.5f, px * 0.5f, f - 0.5f);

    // the normal from the field's slope, one texel either side; y grows downwards
    vec2 stepU = vec2(uBox.z, 0.0f);
    vec2 stepV = vec2(0.0f, -uBox.w);
    vec2 grad = vec2(body(uv + stepU) - body(uv - stepU), body(uv + stepV) - body(uv - stepV)) * (0.5f / uScale.x);
    // the surface is a dome over the field: steep at the edge, flat inside
    float u = clamp((f - 0.5f) * 2.0f, 0.0f, 1.0f);
    float h = sqrt(max(2.0f * u - u * u, 1e-4f));
    vec2 slope = grad * (2.0f * (1.0f - u) / h) * uScale.y;
    vec3 n = normalize(vec3(-slope, 1.0f));

    vec3 colour = uColour.rgb;
    float player = uLook.y;
    float membrane = 1.0f - clamp(c.b / max(c.r, 0.25f), 0.0f, 1.0f);
    vec3 lightDir = normalize(vec3(-0.35f, -0.55f, 0.76f));
    float diffuse = max(dot(n, lightDir), 0.0f);
    float shine = pow(max(dot(n, normalize(lightDir + vec3(0.0f, 0.0f, 1.0f))), 0.0f), 28.0f);
    float fresnel = pow(max(1.0f - n.z, 0.0f), 1.8f);
    vec2 outward = -normalize(vec2(grad.x, grad.y) + vec2(1e-5f, 0.0f));
    float fromAbove = max(0.0f, dot(outward, vec2(-0.55f, -0.83f)));
    float fromBelow = max(0.0f, dot(outward, vec2(0.55f, 0.83f)));

    // the rim is what makes it glow: brighter towards the light, a warm counter light opposite
    vec3 rim = mix(colour, vec3(1.0f), 0.5f) * fresnel * (0.55f + 0.3f * fromAbove * fromAbove);
    vec3 counter = vec3(1.0f, 0.86f, 0.78f) * fresnel * fresnel * fromBelow * fromBelow * 0.5f;
    // the inner light: soft where the field is high, a brighter core on the segments' axes
    float core = clamp(c.a, 0.0f, 1.0f);
    vec3 inner = colour * (0.2f * smoothstep(0.45f, 1.0f, u) + 0.3f * core * (1.0f - membrane) + 0.1f * player);
    vec3 filled = colour * (0.74f + 0.3f * diffuse) + inner;
    float alpha = mix(0.55f, 0.3f, membrane);
    float rimScale = (1.0f + 0.6f * membrane) * (1.0f + 0.7f * uLook.z) * (1.0f + 0.25f * player);
    vec3 light = (rim + counter) * rimScale + vec3(1.0f) * shine * 0.5f + colour * membrane * 0.15f;

    // the open mouth: dark water shows where the wedge took the body away
    float inside = smoothstep(-px * 0.5f, px * 0.5f, c.r - 0.5f);
    float mouth = smoothstep(0.0f, 0.6f, c.g) * inside;
    float mouthAlpha = 0.8f * mouth;
    float a = alpha * cov;
    vec3 rgb = filled * a + light * cov * (1.0f - mouth);
    float outAlpha = mix(a, mouthAlpha, mouth);
    rgb = mix(rgb, uWater * mouthAlpha, mouth);

    // the glow outside: every creature carries a faint one in its colour, the player a wider one
    float glow = (1.0f - cov) * (0.14f + 0.16f * player) * smoothstep(0.0f, 0.5f, f);
    rgb += colour * glow * (1.0f - membrane * 0.5f);
    outColour = vec4(rgb * uColour.w * uLook.w, outAlpha * uColour.w * uLook.w);
}
"""
}
