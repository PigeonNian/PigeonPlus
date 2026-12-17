#version 150
in vec3 localPos;
flat in vec3 eye;
flat in vec2 jet; // clock in ticks, unobstructed portion in blocks
flat in float progress;
flat in float shutdown;
flat in float bound;
flat in int fuel;
uniform sampler2D SceneDepth;
uniform mat4 ProjMat;
out vec4 fragColor;

// Density-weighted emission in nozzle-local coordinates.
vec4 sampleJet(vec3 p, float height, float width) {
    float t = clamp(p.y / height, 0.0, 1.0);
    float wave = 32.0 * t - 0.62 * jet.x;
    vec2 offset = vec2(sin(wave), cos(1.32 * wave)) * (0.004 + 0.035 * t * t);
    float r = length(p.xz / width - offset);
    float front = 1.0;
    float flare = 0.0;
    float pressure = 1.0;
    float gas = 1.0;
    if (progress < 1.0 || shutdown > 0.0) {
        float churn = sin(wave * 1.63 + 2.0 * p.x) * cos(1.3 * wave + 2.4 * p.z);
        float arrival = progress - 0.39 * t;
        float release = shutdown - 0.56 * t;
        front = smoothstep(0.0, 0.10, arrival + 0.26 * shutdown - 0.014 * churn);
        float ignition = smoothstep(0.0, 0.075, progress);
        flare = ignition * (1.0 - smoothstep(0.16, 0.55, arrival)) * (1.0 - smoothstep(0.0, 0.25, shutdown));
        pressure = smoothstep(0.25, 0.60, arrival) * (1.0 - smoothstep(0.0, 0.17, release));
        gas = ignition * (1.0 - smoothstep(0.0, 0.31, release + 0.035 * churn * shutdown))
            * (1.0 - smoothstep(0.0, 0.94, shutdown));
        float spread = flare * smoothstep(0.0, 0.30, t) * (2.45 + 0.34 * churn);
        r /= 1.0 + spread + 0.26 * smoothstep(0.0, 0.24, release);
    }
    float phase = (t * (9.7 + 1.5 * t) + 0.50 + 0.012 * sin(jet.x * 0.41));
    float cell = fract(phase);
    // Phase starts halfway through the nozzle cell. Only cells 1, 2 and 3 form diamonds.
    float shocks = smoothstep(1.0, 1.04, phase) * (1.0 - smoothstep(3.75, 4.0, phase));
    shocks *= pressure;
    float strength = exp(-7.4 * t) * shocks;
    float radius = (0.47 - 0.15 * t + 0.065 * strength * sin(phase * 6.28318))
        * (1.0 + (0.012 + t * 0.055) * sin(wave + 4.0 * r));
    float d = r / radius;
    float envelope = 1.0 - smoothstep(0.53, 1.29, d);
    float halo = exp(-1.9 * d * d);
    float tip = 1.0 - smoothstep(0.46, 1.0, t);
    // Taper both ends of each shock cell. Fade the highlights independently of the rim.
    float shockFade = shocks * (1.0 - 0.65 * t);
    const float shockScale = 0.88;
    float diamond = min(cell / 0.33, (1.0 - cell) / 0.67) - (1.0 - shockScale);
    float cone = 1.0 - smoothstep(0.73 * diamond - 0.09, 0.73 * diamond + 0.09, d);
    float throat = exp(-t * 91.0) * (1.0 - smoothstep(0.5, 1.0, d));
    float hot = max(throat, cone * shockFade);
    vec3 base;
    vec3 core = vec3(0.91, 0.96, 1.0);
    float density = 1.65;
    // All fuels share the same density profile. Only emission color varies.
    float glow = max(hot, halo * (1.0 - smoothstep(0.0, 0.56, t)));
    if (fuel == 1) {
        base = mix(vec3(1.0, 0.68, 0.12), vec3(1.0, 0.18, 0.035), smoothstep(0.0, 0.85, t));
        core = vec3(1.0, 0.99, 0.82);
        hot = max(hot, 0.22 * glow);
    } else if (fuel == 2) {
        // A white mouth and a rippling golden rim around a darker amber center.
        float drift = sin(wave * 0.73 + 3.0 * d) * sin(wave * 1.19 - 4.0 * d);
        float band = 0.72 + 0.08 * drift - 0.13 * t;
        float rim = 1.0 - smoothstep(0.04, 0.28, abs(d - band));
        float warmth = 0.5 + 0.5 * shocks * sin(phase * 6.28318 + 2.0 * drift);
        base = mix(vec3(0.78, 0.28, 0.055), vec3(1.0, 0.50, 0.11), warmth);
        base = mix(base, vec3(1.0, 0.72, 0.32), rim * (0.92 - 0.42 * t));
        core = vec3(1.0, 0.98, 0.88);
        hot = max(hot, 1.0 - smoothstep(0.018, 0.053, t));
    } else {
        // Methane keeps a cool rim around a warmer, translucent plume.
        float downstream = smoothstep(0.03, 0.63, t);
        vec3 rim = mix(vec3(0.43, 0.61, 1.0), vec3(0.67, 0.62, 1.0), downstream);
        vec3 center = mix(vec3(0.68, 0.79, 1.0), vec3(1.0, 0.74, 0.93), smoothstep(0.0, 0.36, t));
        base = mix(rim, center, 1.0 - smoothstep(0.36, 0.96, d));
        float strand = abs(d - 0.34 - 0.08 * sin(wave * 0.58));
        float warmth = (1.0 - smoothstep(0.03, 0.18, strand))
            * smoothstep(0.02, 0.09, t) * (1.0 - smoothstep(0.22, 0.55, t));
        base = mix(base, vec3(1.0, 0.61, 0.51), 0.68 * warmth);
        core = vec3(0.86, 0.95, 1.0);
    }
    vec3 color = mix(base * (0.82 + 0.28 * halo), core, hot);
    float mass = (envelope + 0.32 * halo + 4.0 * glow) * density * tip * (1.0 - 0.53 * t);
    if (progress < 1.0 || shutdown > 0.0) {
        vec3 flash = mix(vec3(1.0, 0.52, 0.24), vec3(1.0, 0.99, 0.96), 1.0 - smoothstep(0.44, 1.12, d));
        color = mix(color, flash, flare);
        mass *= front * gas * (1.0 + 0.85 * flare) * (1.0 - smoothstep(0.80 * bound, 0.94 * bound, length(p.xz)));
    }
    return vec4(color * mass, mass);
}

void main() {
    vec3 ray = normalize(localPos - eye);
    vec3 inv = 1.0 / mix(ray, vec3(0.000001), lessThan(abs(ray), vec3(0.000001)));
    vec3 a = (vec3(-bound, 0.0, -bound) - eye) * inv;
    vec3 b = (vec3(bound, jet.y, bound) - eye) * inv;
    vec3 lo = min(a, b), hi = max(a, b);
    float start = max(0.0, max(lo.x, max(lo.y, lo.z)));
    float end = min(hi.x, min(hi.y, hi.z));
    // Convert opaque depth to clip W, then to distance along the same local ray.
    // The proxy surface may be closer than the nozzle wall even when the gas is behind it.
    float depth = texelFetch(SceneDepth, ivec2(gl_FragCoord.xy), 0).r;
    if (depth < 1.0) {
        float ndc = depth * 2.0 - 1.0;
        float sceneW = ProjMat[3][2] / (ndc + ProjMat[2][2]);
        end = min(end, sceneW * gl_FragCoord.w * length(localPos - eye));
    }
    if (end <= start) discard;
    float height = 16.0;
    float width = 1.6;
    int steps = int(clamp(ceil((end - start) * 8.0 / width), 12.0, 56.0));
    float ds = (end - start) / float(steps);
    vec4 sum = vec4(0.0);
    for (int i = 0; i < steps; ++i) {
        vec3 p = eye + ray * (start + (float(i) + 0.5) * ds);
        sum += sampleJet(p, height, width);
    }
    if (sum.a < 0.001) discard;
    fragColor = vec4(sum.rgb / sum.a, 1.0 - exp(-sum.a * ds / width));
}
