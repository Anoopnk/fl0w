package tv.flow.game.gl.scene

/**
 * The `main` of the food fragment shader in three parts that `FoodShapes` joins in this order;
 * `FoodGlsl` has its helpers. The first part opens the chain of kinds and ends with the egg,
 * the second has the travel cells and the ball, the third closes the chain and adds the halo.
 */
internal object FoodMainGlsl {
    const val START = """
void main() {
    vec2 p = vLocal;
    float t = uTime;
    vec3 rgb = vec3(0.0f);
    float cov = 0.0f;
    vec3 haloTint = vec3(1.0f);
    float halo = 0.2f;
    float d = 1e3f;
    int kind = int(vKind + 0.5f);

    if (kind == 0) {
        // a cell with its dots as bumps on the rim, turning slowly
        int n = int(clamp(vExtra, 1.0f, 5.0f) + 0.5f);
        d = length(p) - 1.0f;
        for (int i = 0; i < 5; i++) {
            if (i < n) {
                float angle = float(i) * TAU / float(n) + t * 0.2f;
                d = min(d, length(p - vec2(cos(angle), sin(angle)) * 0.85f) - 0.45f);
            }
        }
        float px = max(fwidth(d), 1e-5f);
        over(rgb, cov, cover(d, px), sphere(vec3(1.0f), length(p)));
    } else if (kind == 1) {
        // the gold triangle, outlined, pointing up and turning slowly
        float c = cos(t * 0.6f);
        float s = sin(t * 0.6f);
        d = triangle(vec2(p.x * c + p.y * s, p.x * s - p.y * c), 1.2f);
        float px = max(fwidth(d), 1e-5f);
        over(rgb, cov, cover(d, px) * 0.92f, vec3(1.0f, 0.827f, 0.415f));
        over(rgb, cov, cover(abs(d) - max(px * 0.5f, 0.05f), px), vec3(1.0f, 0.949f, 0.753f));
        haloTint = vec3(1.0f, 0.827f, 0.415f);
        halo = 0.35f;
    } else if (kind == 2) {
        // the white puff-ball: ten petals around a disc, a warm heart
        for (int i = 0; i < 10; i++) {
            float angle = float(i) * TAU / 10.0f + t * 0.15f;
            d = min(d, length(p - vec2(cos(angle), sin(angle)) * 0.78f) - 0.52f);
        }
        d = min(d, length(p) - 0.98f);
        float px = max(fwidth(d), 1e-5f);
        float heart = 1.0f - smoothstep(0.5f, 0.72f, length(p));
        over(rgb, cov, cover(d, px), mix(sphere(vec3(1.0f), length(p)), vec3(1.0f, 0.914f, 0.659f), heart * 0.8f));
        halo = 0.24f;
    } else if (kind == 6) {
        // a credit circle: a white ring
        float rr = length(p);
        d = abs(rr - 1.0f) - 0.12f;
        float px = max(fwidth(d), 1e-5f);
        d = abs(rr - 1.0f) - max(0.06f, px * 0.75f);
        over(rgb, cov, cover(d, px), vec3(1.0f));
    } else if (kind == 7) {
        // an egg: 1 : 1.35, in its creature's colour, with a white nucleus
        vec2 q = p / vec2(1.0f, 1.35f);
        vec3 tint = vec3(0.957f, 0.984f, 1.0f);
        int k = int(vExtra + 0.5f);
        if (k == 0) tint = vec3(0.624f, 0.847f, 1.0f);
        if (k == 1) tint = vec3(1.0f, 0.690f, 0.784f);
        if (k == 2) tint = vec3(0.624f, 1.0f, 0.878f);
        if (k == 3) tint = vec3(0.949f, 1.0f, 0.541f);
        if (k == 4) tint = vec3(1.0f, 0.541f, 0.627f);
        d = (length(q) - 1.0f) * 1.17f;
        float px = max(fwidth(d), 1e-5f);
        float core = cover((length(q) - 0.5f) * 1.17f, px) * 0.7f;
        over(rgb, cov, cover(d, px), mix(sphere(tint, length(q)), vec3(1.0f), core));
        haloTint = tint;
        halo = 0.35f;
"""

    const val TRAVEL_AND_BALL = """
    } else if (kind == 3 || kind == 4) {
        // a red or blue travel cell: a waving flagellum trails, three chevrons flash the way
        float down = kind == 3 ? 1.0f : -1.0f;
        vec3 tint = kind == 3 ? vec3(1.0f, 0.298f, 0.267f) : vec3(0.247f, 0.663f, 0.961f);
        vec2 q = vec2(p.x, p.y - down * 0.95f);
        float rr = length(q);
        float px = max(fwidth(rr), 1e-5f);
        float hair = max(px * 0.5f, 0.03f);
        vec2 from = vec2(0.0f, -down);
        float tail = 1e3f;
        for (int i = 1; i <= 8; i++) {
            float f = float(i) / 8.0f;
            vec2 to = vec2(sin(f * 5.0f - t * 4.0f) * 0.35f * f, -down * (1.0f + 2.2f * f));
            tail = min(tail, distToSegment(q, from, to));
            from = to;
        }
        over(rgb, cov, cover(tail - hair, px) * 0.7f, vec3(1.0f));
        over(rgb, cov, cover(rr - 1.0f, px), sphere(tint, rr));
        over(rgb, cov, cover(rr - 0.5f, px) * 0.92f, vec3(1.0f));
        float phase = floor(t * 2.0f);
        for (int k = 0; k < 3; k++) {
            float cy = (float(k) - 1.0f) * 0.5f * down;
            vec2 tip = vec2(0.0f, cy + 0.3f * down);
            float chevron = min(distToSegment(q, vec2(-0.52f, cy - 0.3f * down), tip),
                distToSegment(q, tip, vec2(0.52f, cy - 0.3f * down)));
            float lit = mod(float(k) + phase, 3.0f) < 0.5f ? 1.0f : 0.35f;
            over(rgb, cov, cover(chevron - 0.1f, px) * lit, vec3(1.0f));
        }
        d = rr - 1.0f;
        haloTint = tint;
        halo = 0.7f;
    } else if (kind == 5) {
        // the game-complete ball: a white-gold sphere with two rings turning around it
        float rr = length(p);
        float px = max(fwidth(rr), 1e-5f);
        float c = cos(t * 0.8f);
        float s = sin(t * 0.8f);
        vec2 first = vec2(p.x * c + p.y * s, (-p.x * s + p.y * c) / 0.35f);
        float c2 = cos(-t * 0.6f + 1.1f);
        float s2 = sin(-t * 0.6f + 1.1f);
        vec2 second = vec2((p.x * c2 + p.y * s2) / 0.35f, -p.x * s2 + p.y * c2);
        float ring = min(abs(length(first) - 1.3f), abs(length(second) - 1.3f)) - max(px * 0.5f, 0.03f);
        float z = sqrt(max(1.0f - rr * rr, 0.0f));
        vec3 tint = vec3(1.0f, 0.941f, 0.753f);
        vec3 ball = mix(tint * 0.9f, vec3(1.0f), z) + vec3(1.0f, 0.95f, 0.8f) * exp(-rr * rr * 5.0f) * 0.35f;
        over(rgb, cov, cover(rr - 1.0f, px), ball);
        over(rgb, cov, cover(ring, px) * 0.8f, vec3(1.0f, 0.97f, 0.88f));
        d = min(rr - 1.0f, ring);
        haloTint = tint;
        halo = 0.5f;
"""

    const val END = """    }
    float away = max(d, 0.0f);
    float edge = 1.0f - smoothstep(0.78f, 0.98f,
        max(abs(vLocal.x) / max(vExtent.x, 1e-3f), abs(vLocal.y) / max(vExtent.y, 1e-3f)));
    vec3 light = haloTint * halo * exp(-2.1f * away) * (1.0f - cov) * edge;
    float alpha = cov * uPlane.w;
    outColour = vec4(rgb * alpha + light * uPlane.w, alpha);
}
"""
}
