#version 150
in vec3 localPos;
flat in vec3 eye;
flat in vec2 jet;
flat in float progress;
flat in float shutdown;
flat in float bound;
flat in int fuel;
uniform sampler2D SceneDepth;
uniform sampler2D SceneColor;
uniform mat4 ProjMat;
uniform float LightRadius;
uniform int SurfacePass;
out vec4 fragColor;

const int KEROSENE = 1;
const int HYDROGEN = 2;
const float HEIGHT = 16.0;

// 相邻格点平滑过渡，使掠过喷口的细节能沿喷流连续移动。
float flowNoise(vec2 position) {
    vec2 cell = floor(position);
    vec2 f = fract(position);
    f = f * f * (3.0 - 2.0 * f);
    vec4 x = cell.x + vec4(0.0, 1.0, 0.0, 1.0);
    vec4 y = cell.y + vec4(0.0, 0.0, 1.0, 1.0);
    uvec4 hash = uvec4(ivec4(x)) * 0x9e3779b9u + uvec4(ivec4(y)) * 0x85ebca6bu;
    hash = (hash ^ (hash >> 16u)) * 0x7feb352du;
    vec4 values = vec4(hash >> 8u) * (2.0 / 16777216.0) - 1.0;
    vec2 rows = mix(values.xz, values.yw, f.x);
    return mix(rows.x, rows.y, f.y);
}

// 先沿轴向传播点火前沿，再建立激波。提前关机时只释放已经喷出的燃气。
vec4 sampleJet(vec3 p, inout vec2 distortion) {
    float t = clamp(p.y / HEIGHT, 0.0, 1.0);
    float opacity = 1.0;
    float pressure = 1.0;
    float flash = 0.0;
    float spread = 1.0;
    if (progress < 1.0 || shutdown > 0.0) {
        float wave = t * 32.0 - jet.x * 0.62;
        float churn = sin(1.27 * wave + 2.8 * p.x) * cos(wave - 2.3 * p.z);
        float arrival = progress - 0.55 * t + 0.025 * churn;
        float release = shutdown - 0.62 * t;
        opacity = smoothstep(0.0, 0.09, progress) * smoothstep(0.0, 0.13, arrival + 0.26 * shutdown);
        opacity *= (1.0 - smoothstep(0.0, 0.32, release + 0.05 * churn * shutdown))
            * (1.0 - smoothstep(0.0, 0.97, shutdown));
        if (opacity <= 0.0) {
            return vec4(0.0);
        }
        float buildup = smoothstep(0.09, 0.41, arrival);
        pressure = buildup * (1.0 - smoothstep(0.0, 0.15, release));
        flash = (1.0 - buildup) * (1.0 - smoothstep(0.0, 0.24, shutdown));
        spread += flash * smoothstep(0.0, 0.24, t) * (1.65 + 0.27 * churn) + 0.25 * smoothstep(0.0, 0.22, release);
    }

    bool hydrogen = fuel == HYDROGEN;
    bool kerosene = fuel == KEROSENE;
    float tail = smoothstep(kerosene ? 0.32 : 0.46, 0.89, t);
    // 不同横向位置的细流独立变化，避免整个截面一起变亮或变暗。
    vec2 q = p.xz / spread;
    float stream = (t - jet.x * 0.194) * 3.6;
    vec2 flow = vec2(flowNoise(vec2(q.x * 5.3, stream)), flowNoise(vec2(q.y * 5.3, stream + 37.0)));
    float detail = flowNoise(vec2(dot(q, vec2(5.7, -4.3)), (t - jet.x * 0.25) * 4.1));
    float streak = 0.36 * (flow.x + flow.y) + 0.28 * detail;

    // 激波间距随距离缩短，气流边界的膨胀幅度随压力衰减。
    bool methane = !hydrogen && !kerosene;
    float frequency = hydrogen ? 6.0 : (kerosene ? 5.3 : 9.35);
    float phase = max(0.0, t * (frequency + 1.7 * t) + (methane ? -0.16 : 0.12));
    float cell = fract(phase);
    float shockFade = methane ? smoothstep(3.25, 4.0, phase) : smoothstep(0.40, 0.71, t);
    float shock = pressure * exp(-t * (kerosene ? 6.4 : 3.7)) * (1.0 - shockFade);
    float radius;
    if (hydrogen) {
        float neck = smoothstep(0.0, 0.08, t) * (1.0 - smoothstep(0.08, 0.24, t));
        radius = 0.62 - 0.10 * neck * pressure + 0.21 * smoothstep(0.18, 0.88, t);
        radius *= 1.0 + (0.012 + 0.09 * tail) * detail;
    } else if (kerosene) {
        float mixing = smoothstep(0.035, 0.65, t);
        float roll = flowNoise(vec2(dot(q, vec2(2.6, 3.1)) + streak, 14.0 * (t - 0.072 * jet.x) + detail));
        radius = (0.62 + 0.23 * smoothstep(0.025, 0.32, t) + 0.15 * mixing) * 0.90;
        radius *= 1.0 + 0.025 * shock * sin(6.283185 * phase) + mixing * (0.23 * roll + 0.10 * detail);
    } else {
        float expansion = smoothstep(0.09, 0.75, t);
        radius = 0.62 - 0.085 * pressure * smoothstep(0.0, 0.10, t) + 0.31 * expansion;
        radius *= 1.0 + 0.095 * shock * sin(6.283185 * phase)
            + (0.012 + 0.12 * tail) * detail + 0.055 * tail * (flow.x - flow.y);
    }
    float d = length(q) / radius;
    // 中心按距离衰减，仅让外缘细焰改变消散位置。
    float fringe = tail * smoothstep(0.25, 0.92, d);
    float fade = t + (0.025 + 0.045 * tail) * d * d - 0.065 * fringe * (flow.x - flow.y);
    float tip = (1.0 - smoothstep(kerosene ? 0.41 : 0.53, 1.0, fade)) * (1.0 - smoothstep(0.89, 1.0, t));
    float edge = length(p.xz) / mix(1.5, bound, flash);
    opacity *= tip * (1.0 - smoothstep(0.78, 0.99, edge));
    if (opacity <= 0.0) {
        return vec4(0.0);
    }

    // 每道亮锥从靠喷口的轴心向下游张开，周期交界处只淡出亮度，避免半径回缩形成菱形。
    float cone = clamp((cell - 0.08) / 0.80, 0.0, 1.0);
    float coneRadius = (methane ? 0.41 : 0.68) * cone;
    float shell = (d - coneRadius) / mix(0.085, 0.14, cone);
    float ridge = exp(-shell * shell);
    float interior = 1.0 - smoothstep(-1.2, 1.2, shell);
    float coneLight = shock * smoothstep(0.06, 0.16, cell) * (1.0 - smoothstep(0.84, 0.96, cell));
    float throat = exp(-t * (methane ? 62.0 : 32.0)) * (1.0 - smoothstep(0.55, 1.04, d));
    float core = exp(-2.9 * d * d);
    float mantle = 1.0 - smoothstep(0.62, 1.22, d);
    float halo = exp(-0.95 * d * d);
    float turbulence = 1.0 + (0.06 + 0.30 * smoothstep(0.22, 0.95, d) + 0.08 * tail) * streak;
    float plume = (mantle + 0.28 * halo) * turbulence * (1.0 - 0.57 * t);
    distortion += opacity * halo * (flow + vec2(detail, -detail)) * (hydrogen ? 1.4 : 1.0);
    if (hydrogen) {
        // 透过稀薄的氢氧喷流仍能看清背景，亮度主要来自喷口和前几道激波。
        float band = d - 0.82 - 0.07 * detail;
        float sheath = exp(-32.0 * band * band) * (1.0 + 0.42 * streak);
        float hot = 3.2 * throat + 0.46 * core * exp(-7.5 * t);
        float shockLight = coneLight * (0.86 * ridge + 0.62 * interior) * (1.0 - smoothstep(0.20, 0.50, t));
        float mist = (0.19 * plume + 0.095 * sheath + 0.035 * halo) * (1.0 - 0.66 * t);
        vec3 vapor = mix(vec3(0.48, 0.69, 1.0), vec3(0.83, 0.81, 0.91), smoothstep(0.06, 0.48, t));
        vec3 emission = vec3(0.86, 0.95, 1.0) * hot + vec3(0.66, 0.72, 1.0) * shockLight + vapor * mist;
        float mass = hot + shockLight + mist;
        vec3 ignition = vec3(0.81, 0.91, 1.0) * mass;
        return vec4(mix(emission, ignition, flash), mass) * opacity;
    }

    if (kerosene) {
        // 外缘的卷流切入亮芯，中心保持连续，避免整股火焰同步伸缩。
        float rim = smoothstep(0.32, 0.95, d);
        float curl = flowNoise(vec2(5.0 * d + detail, 21.0 * (t - 0.055 * jet.x) + 1.7 * streak));
        float breakup = smoothstep(0.06, 0.59, t) * rim * (curl + 0.55 * streak);
        float whiteCore = 1.0 - smoothstep(0.46, 0.94, d - 0.28 * breakup + 0.24 * tail);
        // 白芯接近饱和时，压低锥面外的亮度才能看清激波边界。
        whiteCore *= 1.0 - 0.86 * pressure * (1.0 - smoothstep(0.10, 0.48, t));
        float compression = coneLight * (1.4 * ridge + 2.3 * interior);
        float hot = 3.5 * throat + compression + (2.55 + 0.85 * core) * whiteCore * (1.0 - 0.84 * tail);
        float gold = (2.25 + 0.95 * breakup) * plume;
        float fringeGlow = exp(-0.62 * d * d) * (0.82 + 0.32 * streak) + mantle * rim * (0.83 + 0.50 * breakup);
        vec3 warmWhite = vec3(1.0, 0.98, 0.91);
        vec3 amber = mix(vec3(1.0, 0.69, 0.16), vec3(1.0, 0.38, 0.065), tail);
        vec3 emission = warmWhite * hot + amber * gold + vec3(1.0, 0.26, 0.04) * fringeGlow;
        float mass = hot + gold + fringeGlow;
        // 点火时各股亮纹先后连成白芯，建压后仅保留外缘的扰动。
        float ignition = mix(0.16, 0.85, smoothstep(-0.42, 0.52, streak));
        vec3 flare = vec3(1.0, 0.29, 0.045) * (mass - throat) + warmWhite * throat;
        return vec4(mix(emission, flare, flash), mass) * opacity * mix(1.0, ignition, flash);
    }

    // 甲烷焰的亮度集中在喷口和激波面，透过较暗的波间区域仍能看见背景。
    float mixing = smoothstep(0.10, 0.57, t);
    float shear = d - 0.92 - 0.095 * detail - 0.12 * mixing * streak;
    float jacket = exp(-34.0 * shear * shear) * (1.0 + 0.62 * streak);
    float blue = (0.50 * mantle + 0.18 * halo) * (1.0 - 0.90 * mixing);
    float hot = 2.5 * throat + coneLight * (0.84 * ridge + 1.12 * interior + 0.14 * core);
    float wisps = smoothstep(-0.12, 0.65, streak + 0.32 * detail);
    float exhaust = smoothstep(0.0, 0.095, t) * (0.43 * jacket + mixing * (0.64 * plume + 0.62 * mantle * wisps));
    vec3 downstream = mix(vec3(0.92, 0.28, 0.45), vec3(1.0, 0.48, 0.76), mixing);
    vec3 emission = vec3(0.06, 0.38, 1.0) * blue + vec3(0.57, 0.83, 1.0) * hot + downstream * exhaust;
    float mass = blue + hot + exhaust;
    vec3 ignition = vec3(1.0, 0.47, 0.18) * (mass - throat) + vec3(0.93, 0.98, 1.0) * throat;
    return vec4(mix(emission, ignition, flash), mass) * opacity;
}

// 受光面位于喷焰之外时只计算照明，跳过体积采样。
vec4 integrateJet(vec3 ray, float rayScale, float sceneDistance) {
    vec3 inv = 1.0 / mix(ray, vec3(0.000001), lessThan(abs(ray), vec3(0.000001)));
    // 用最远处的建压进度限制采样范围，避免点火结束时代理盒缩小引起折射跳变。
    float expansion = (1.0 - smoothstep(0.09, 0.41, progress - 0.575)) * (1.0 - smoothstep(0.0, 0.24, shutdown));
    float extent = mix(1.5, bound, expansion);
    vec3 a = (vec3(-extent, 0.0, -extent) - eye) * inv;
    vec3 b = (vec3(extent, jet.y, extent) - eye) * inv;
    vec3 lo = min(a, b), hi = max(a, b);
    float start = max(0.0, max(lo.x, max(lo.y, lo.z)));
    float end = min(sceneDistance, min(hi.x, min(hi.y, hi.z)));
    if (end <= start) {
        return vec4(0.0);
    }
    int steps = int(clamp(ceil((end - start) * 5.0), 12.0, 56.0));
    float ds = (end - start) / float(steps);
    vec4 sum = vec4(0.0);
    vec2 distortion = vec2(0.0);
    for (int i = 0; i < steps; ++i) {
        vec3 p = eye + ray * (start + (float(i) + 0.5) * ds);
        sum += sampleJet(p, distortion);
    }
    sum *= ds;
    if (sum.a < 0.001) {
        return vec4(0.0);
    }
    vec3 light = 1.0 - exp(-sum.rgb);
    float alpha = 1.0 - exp(-sum.a);
    // 仅折射喷流后方的场景，避免前景方块边缘被拖入火焰。
    vec2 size = vec2(textureSize(SceneColor, 0));
    vec2 shift = clamp(distortion * ds, -1.0, 1.0) * min(0.004, 0.12 / max(start, 1.0)) * size.y;
    vec2 pixel = clamp(gl_FragCoord.xy + shift, vec2(0.5), size - 0.5);
    // 颜色插值覆盖四个纹素，任何一个属于前景都会把方块轮廓带进火焰。
    ivec2 low = ivec2(floor(pixel - 0.5));
    ivec2 high = ivec2(ceil(pixel - 0.5));
    float nearest = min(min(texelFetch(SceneDepth, low, 0).r, texelFetch(SceneDepth, high, 0).r),
        min(texelFetch(SceneDepth, ivec2(low.x, high.y), 0).r, texelFetch(SceneDepth, ivec2(high.x, low.y), 0).r));
    if (nearest >= 1.0 || ProjMat[3][2] * rayScale / (nearest * 2.0 - 1.0 + ProjMat[2][2]) >= end) {
        vec3 original = texelFetch(SceneColor, ivec2(gl_FragCoord.xy), 0).rgb;
        vec3 delta = textureLod(SceneColor, pixel / size, 0.0).rgb - original;
        // 只为折射的颜色差分配混合权重，纯色背景下不会额外遮盖其他喷管。
        vec3 room = mix(original, 1.0 - original, step(vec3(0.0), delta));
        vec3 weight = abs(delta) / max(room, vec3(0.0001));
        float heat = (1.0 - alpha) * (1.0 - exp(-length(distortion) * ds * 0.8));
        float coverage = heat * max(weight.r, max(weight.g, weight.b));
        light += heat * delta + coverage * original;
        alpha += coverage;
    }
    return vec4(light, alpha);
}

// 将一段喷流视作线光源，兼顾与轴线平行的地面和正对喷口的墙面。
vec3 surfaceLighting(vec3 surface, vec3 normal) {
    float axis = clamp(surface.y, 0.0, jet.y);
    vec3 nearest = vec3(0.0, axis, 0.0) - surface;
    float distance2 = dot(nearest, nearest);

    float reach = min(3.0, 1.0 + 0.55 * sqrt(distance2));
    float low = max(0.0, axis - reach);
    float high = min(jet.y, axis + reach);
    vec3 energy = vec3(0.0);
    for (int i = 0; i < 3; ++i) {
        float y = mix(low, high, (float(i) + 0.5) / 3.0);
        vec3 toLight = vec3(0.0, y, 0.0) - surface;
        float d2 = dot(toLight, toLight);
        float incidence = max(dot(normal, toLight), 0.0) * inversesqrt(d2 + 0.12);
        float falloff = max(0.0, 1.0 - d2 / (LightRadius * LightRadius));
        float t = y / HEIGHT;
        // 点火前沿和停机后的残焰与体积采样使用相同的传播速度。
        float arrival = progress - 0.55 * t + 0.26 * shutdown;
        float emission = smoothstep(0.0, 0.13, arrival) * (1.0 - smoothstep(0.0, 0.32, shutdown - 0.62 * t));
        emission *= (1.0 - smoothstep(0.0, 1.0, t)) * (1.0 - 0.55 * t);
        vec3 tint;
        if (fuel == KEROSENE) {
            tint = vec3(1.0, 0.46, 0.12);
        } else if (fuel == HYDROGEN) {
            tint = vec3(0.43, 0.65, 1.0) * 0.72;
        } else {
            tint = mix(vec3(0.16, 0.49, 1.0), vec3(0.95, 0.28, 0.55), smoothstep(0.08, 0.52, t));
        }
        energy += tint * emission * incidence * falloff * falloff / (1.0 + 0.45 * d2);
    }
    float pulse = 1.0 + 0.055 * sin(jet.x * 0.51 - axis * 0.9) + 0.035 * sin(jet.x * 1.27 + axis);
    return energy * min(1.0, (high - low) * 0.5) * pulse
        * smoothstep(0.0, 0.09, progress) * (1.0 - smoothstep(0.0, 0.97, shutdown));
}

float viewDepth(ivec2 pixel) {
    float depth = texelFetch(SceneDepth, pixel, 0).r;
    return depth < 1.0 ? ProjMat[3][2] / (depth * 2.0 - 1.0 + ProjMat[2][2]) : 1e6;
}

// 在轮廓边缘选择深度更接近的邻点，避免用背景重建前景法线。
vec3 tangent(ivec2 pixel, ivec2 stepUV, vec3 ray, vec3 stepRay, float w) {
    ivec2 limit = textureSize(SceneDepth, 0) - 1;
    ivec2 previousPixel = pixel - stepUV;
    ivec2 nextPixel = pixel + stepUV;
    bool previousValid = all(greaterThanEqual(previousPixel, ivec2(0)));
    bool nextValid = all(lessThanEqual(nextPixel, limit));
    float prev = previousValid ? viewDepth(previousPixel) : w;
    float next = nextValid ? viewDepth(nextPixel) : w;
    if (!nextValid || (previousValid && abs(prev - w) < abs(next - w))) {
        return normalize(stepRay * prev + ray * (w - prev));
    }
    return normalize(stepRay * next + ray * (next - w));
}

// 将受光点到喷流的线段投到屏幕上，用已有的深度纹理检测中途遮挡。
float visibility(vec3 projection, float w) {
    ivec2 size = textureSize(SceneDepth, 0);
    float shadow = 0.0;
    for (int i = 1; i <= 6; ++i) {
        float t = float(i) / 7.0;
        float sampleW = w + projection.z * t;
        if (sampleW <= 0.0) {
            break;
        }
        vec2 uv = gl_FragCoord.xy + projection.xy * t / sampleW;
        if (any(lessThan(uv, vec2(0.0))) || any(greaterThanEqual(uv, vec2(size)))) {
            break;
        }
        float gap = sampleW - viewDepth(ivec2(uv));
        // 只考虑线段附近的遮挡，远离光路的前景物体不投影到背景上。
        shadow = max(shadow, smoothstep(0.04, 0.14, gap) * (1.0 - smoothstep(1.25, 2.0, gap)));
    }
    return 1.0 - shadow;
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec3 rayPerW = (localPos - eye) * gl_FragCoord.w;
    float w = viewDepth(pixel);
    if (SurfacePass == 1) {
        vec3 dx = dFdx(rayPerW);
        vec3 dy = dFdy(rayPerW);
        vec3 surface = eye + rayPerW * w;
        vec3 toLight = vec3(0.0, clamp(surface.y, 0.0, jet.y), 0.0) - surface;
        if (dot(toLight, toLight) >= LightRadius * LightRadius) {
            discard;
        }
        vec3 normal = cross(tangent(pixel, ivec2(1, 0), rayPerW, dx, w), tangent(pixel, ivec2(0, 1), rayPerW, dy, w));
        if (dot(normal, normal) < 1e-8) {
            discard;
        }
        vec3 energy = surfaceLighting(surface, normalize(normal));
        if (max(energy.r, max(energy.g, energy.b)) < 0.001) {
            discard;
        }
        energy *= visibility(inverse(mat3(dx, dy, rayPerW)) * toLight, w);
        vec3 base = texelFetch(SceneColor, pixel, 0).rgb;
        // 房间越暗，越需要从原表面颜色中保留材质的细节。
        vec3 gain = 1.0 - exp(-energy * (0.24 + 1.6 * sqrt(base)));
        fragColor = vec4(gain, 0.0);
        return;
    }
    float rayScale = length(rayPerW);
    vec4 flame = integrateJet(rayPerW / rayScale, rayScale, w * rayScale);
    if (flame.a < 0.001) {
        discard;
    }
    fragColor = vec4(flame.rgb / flame.a, flame.a);
}
