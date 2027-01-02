#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform NozzleFrame {
    mat4 ViewProjection;
    vec4 TerrainFog;
    vec2 DepthToW;
};

layout(location = 0) in vec3 cameraRelative;
layout(location = 1) in vec3 localPos;
layout(location = 2) flat in vec3 eye;
layout(location = 3) flat in vec2 jet;
layout(location = 4) flat in float progress;
layout(location = 5) flat in float shutdown;
layout(location = 6) flat in float bound;
layout(location = 7) flat in int fuel;
layout(location = 8) flat in ivec2 jetMask;
layout(location = 9) flat in ivec2 maskSpan;
layout(location = 10) flat in vec3 plume;
uniform sampler2D JetDepth;
uniform sampler2D SceneDepth;
uniform sampler2D SceneColor;
layout(location = 0) out vec4 fragColor;

const int KEROSENE = 1;
const int HYDROGEN = 2;
const float HEIGHT = 16.0;

// 相邻格点平滑过渡，使掠过喷口的细节能沿喷流连续移动。
float flowNoise(vec2 position) {
    vec2 cell = floor(position);
    vec2 f = fract(position);
    f = f * f * (3.0 - 2.0 * f);
    // 四个格点的初始散列只相差固定步幅，沿时间轴保留浮点加一的舍入方式。
    uint x = uint(int(cell.x)) * 0x9e3779b9u;
    uvec2 row = uvec2(ivec2(cell.y, cell.y + 1)) * 0x85ebca6bu + x;
    uvec4 hash = row.xxyy + uvec4(0u, 0x9e3779b9u, 0u, 0x9e3779b9u);
    hash = (hash ^ (hash >> 16u)) * 0x7feb352du;
    vec4 values = vec4(hash >> 8u) * (2.0 / 16777216.0) - 1.0;
    vec2 rows = mix(values.xz, values.yw, f.x);
    return mix(rows.x, rows.y, f.y);
}

// 先沿轴向传播点火前沿，再建立激波。提前关机时只释放已经喷出的燃气。
vec4 sampleJet(vec3 p, inout vec2 distortion) {
    p *= plume.xyx;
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

    // 圆形喷流以外的采样点对颜色和折射都没有贡献。
    if (dot(p.xz, p.xz) >= bound * bound) {
        return vec4(0.0);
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

    // 甲烷和煤油的亮锥从靠喷口的轴心向下游张开，氢氧使用反向锥面。
    float cone = clamp((cell - 0.08) / 0.80, 0.0, 1.0);
    float coneShape = hydrogen ? 1.0 - cone : cone;
    float coneRadius = (methane ? 0.41 : 0.68) * coneShape;
    float shell = (d - coneRadius) / mix(0.085, 0.14, cone);
    float ridge = exp(-shell * shell);
    float interior = 1.0 - smoothstep(-1.2, 1.2, shell);
    float coneLight = shock * smoothstep(0.06, 0.16, cell) * (1.0 - smoothstep(0.84, 0.96, cell));
    float throat = exp(-t * (methane ? 62.0 : 32.0)) * (1.0 - smoothstep(0.55, 1.04, d));
    float core = exp(-2.9 * d * d);
    float mantle = 1.0 - smoothstep(0.62, 1.22, d);
    float halo = exp(-0.95 * d * d);
    float turbulence = 1.0 + (0.06 + 0.30 * smoothstep(0.22, 0.95, d) + 0.08 * tail) * streak;
    float plumeDensity = (mantle + 0.28 * halo) * turbulence * (1.0 - 0.57 * t);
    distortion += opacity * halo * (flow + vec2(detail, -detail)) * (hydrogen ? 1.4 : 1.0);
    if (hydrogen) {
        // 透过稀薄的氢氧喷流仍能看清背景，亮度主要来自喷口和前几道激波。
        float band = d - 0.82 - 0.07 * detail;
        float sheath = exp(-32.0 * band * band) * (1.0 + 0.42 * streak);
        float hot = 3.2 * throat + 0.46 * core * exp(-7.5 * t);
        float shockLight = coneLight * (0.86 * ridge + 0.62 * interior) * (1.0 - smoothstep(0.20, 0.50, t));
        float mist = (0.19 * plumeDensity + 0.095 * sheath + 0.035 * halo) * (1.0 - 0.66 * t);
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
        float gold = (2.25 + 0.95 * breakup) * plumeDensity;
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
    float exhaust = smoothstep(0.0, 0.095, t) * (0.43 * jacket + mixing * (0.64 * plumeDensity + 0.62 * mantle * wisps));
    vec3 downstream = mix(vec3(0.92, 0.28, 0.45), vec3(1.0, 0.48, 0.76), mixing);
    vec3 emission = vec3(0.06, 0.38, 1.0) * blue + vec3(0.57, 0.83, 1.0) * hot + downstream * exhaust;
    float mass = blue + hot + exhaust;
    vec3 ignition = vec3(1.0, 0.47, 0.18) * (mass - throat) + vec3(0.93, 0.98, 1.0) * throat;
    return vec4(mix(emission, ignition, flash), mass) * opacity;
}

// 喷焰原点在模型高度 16，局部一单位对应 24 个模型像素。
// 只匹配方形腔底、四面内壁和靠开口的窄边，避免把外壳和附近方块染亮。
vec3 nozzleGlow(vec3 surface) {
    vec3 p = surface * 24.0;
    float side = max(abs(p.x), abs(p.z));
    if (p.y < 0.5 || p.y > 16.5 || side > 22.0 || eye.y <= 0.0) {
        return vec3(0.0);
    }
    float base = 1.0 - smoothstep(0.15, 0.5, abs(p.y - 1.0));
    float wall = 1.0 - smoothstep(0.15, 0.5, abs(side - 20.0));
    float lip = (1.0 - smoothstep(0.15, 0.5, abs(p.y - 16.0))) * (1.0 - smoothstep(20.0, 22.0, side));
    float cavity = max(base, wall) * (1.0 - smoothstep(20.0, 20.5, side));
    float mask = max(cavity, 0.45 * lip * smoothstep(19.5, 20.0, side));
    float heat = smoothstep(0.0, 0.24, progress) * (1.0 - smoothstep(0.0, 0.55, shutdown));
    float falloff = 1.0 / (1.0 + dot(p.xz, p.xz) / 420.0 + 0.035 * p.y);
    vec3 tint = fuel == KEROSENE ? vec3(1.0, 0.36, 0.055)
        : (fuel == HYDROGEN ? vec3(0.56, 0.75, 1.0) : vec3(0.12, 0.42, 1.0));
    return tint * (0.75 * mask * heat * falloff);
}

void main() {
    vec3 ray = normalize(localPos - eye);
    vec3 inv = 1.0 / mix(ray, vec3(0.000001), lessThan(abs(ray), vec3(0.000001)));
    // 用最远处的建压进度限制采样范围，避免点火结束时代理盒缩小引起折射跳变。
    float expansion = (1.0 - smoothstep(0.09, 0.41, progress - 0.575)) * (1.0 - smoothstep(0.0, 0.24, shutdown));
    float extent = mix(1.5, bound, expansion);
    vec3 a = (vec3(-extent, 0.0, -extent) - eye) * inv;
    vec3 b = (vec3(extent, jet.y, extent) - eye) * inv;
    vec3 lo = min(a, b), hi = max(a, b);
    float start = max(0.0, max(lo.x, max(lo.y, lo.z)));
    // 同一条射线上的雾距离与局部步长成正比，圆柱雾的高度轴始终取世界 Y 轴。
    float rayLength = length(localPos - eye);
    float cylindrical = max(length(cameraRelative.xz), abs(cameraRelative.y));
    vec2 terrain = TerrainFog.xy * (rayLength / max(cylindrical, 0.00001));
    vec2 environment = TerrainFog.zw * (rayLength / max(length(cameraRelative), 0.00001));
    vec2 fogRange = min(terrain, environment);
    float end = min(fogRange.y, min(hi.x, min(hi.y, hi.z)));
    // 代理盒的背面可能在墙后，按场景深度截断体积采样。
    float depth = texelFetch(SceneDepth, ivec2(gl_FragCoord.xy), 0).r;
    float rayScale = gl_FragCoord.w * rayLength;
    vec3 glow = vec3(0.0);
    if (depth > 0.0) {
        float sceneW = 1.0 / (depth * DepthToW.x + DepthToW.y);
        float distanceToScene = sceneW * rayScale;
        end = min(end, distanceToScene);
        // 包围盒只确定采样范围，实际金属表面由场景深度定位。
        vec3 surface = eye + ray * distanceToScene;
        glow = nozzleGlow(surface) * (1 - smoothstep(fogRange.x, fogRange.y, distanceToScene));
    }
    if (end <= start) {
        discard;
    }
    // 局部遮挡时保留小数步数，避免步数变化时整条射线的采样点跳动。
    float count = clamp((end - start) * 5.0, 12.0, 56.0);
    int steps = int(ceil(count));
    float ds = (end - start) / (jetMask.y > 0 ? count : float(steps));
    vec4 sum = vec4(0.0);
    vec2 distortion = vec2(0.0);
    float visibleMass = 0;
#ifdef VOLUME_DEPTH
    float depthMoment = 0.0;
#endif
    if (jetMask.y == 0 && end <= fogRange.x) {
        // 整段可见时，所有密度都参与合成，折射也可以直接累加。
        for (int i = 0; i < steps; ++i) {
            float distanceAlongRay = min(end - ds * 0.001, start + (float(i) + 0.5) * ds);
            vec4 gas = sampleJet(eye + ray * distanceAlongRay, distortion);
            sum += gas;
#ifdef VOLUME_DEPTH
            depthMoment += distanceAlongRay * gas.a;
#endif
        }
        visibleMass = sum.a;
    } else {
        // 在同一遮挡格中，沿喷流的截止深度恒定。用体积步长作为射线的距离单位。
        vec3 origin = eye + ray * start;
        vec3 stride = ray * ds;
        vec2 grid = (origin.xz * 24 + float(jetMask.y / 2)) / vec2(maskSpan);
        ivec2 cell = ivec2(floor(grid));
        ivec2 direction = ivec2(sign(stride.xz));
        vec2 period = vec2(maskSpan) / max(abs(stride.xz) * 24, vec2(1e-9));
        vec2 crossing = mix(fract(grid), 1 - fract(grid), greaterThanEqual(direction, ivec2(0))) * period;
        float slope = stride.y * 1.5;
        float invSlope = 1 / max(abs(slope), 1e-9);
        for (int i = 0; i < steps; ++i) {
            float middle = float(i) + 0.5;
            float passage = 1;
            if (jetMask.y > 0) {
                // 每步只用可见区间的重心采一次燃气，保留窄缝和两侧的独立透射。
                float begin = float(i);
                float finish = min(begin + 1, count);
                float moment = 0;
                passage = 0;
                while (begin < finish) {
                    float next = min(finish, min(crossing.x, crossing.y));
                    int index = jetMask.x + cell.y * maskSpan.y * jetMask.y + cell.x * maskSpan.x;
                    float limit = texelFetch(JetDepth, ivec2(index & 2047, index >> 11), 0).r * 24.0;
                    float cut = (limit - origin.y * 1.5) * invSlope;
                    float first = slope < 0 ? clamp(-cut, begin, next) : begin;
                    float last = slope < 0 ? next : clamp(cut, begin, next);
                    passage += last - first;
                    moment += (last - first) * ((last + first) * 0.5);
                    if (crossing.x <= next) {
                        cell.x += direction.x;
                        crossing.x += period.x;
                    }
                    if (crossing.y <= next) {
                        cell.y += direction.y;
                        crossing.y += period.y;
                    }
                    begin = next;
                }
                if (passage <= 0) {
                    continue;
                }
                middle = moment / passage;
            }
            float distanceAlongRay = start + middle * ds;
            vec3 p = eye + ray * distanceAlongRay;
            vec2 refraction = vec2(0);
            vec4 gas = sampleJet(p, refraction) * passage;
            distortion += refraction * passage;
            sum += gas;
            float mass = gas.a * (1 - smoothstep(fogRange.x, fogRange.y, distanceAlongRay));
            visibleMass += mass;
#ifdef VOLUME_DEPTH
            depthMoment += distanceAlongRay * mass;
#endif
        }
    }
    // 按燃气密度加权，在亮度映射后应用雾效，避免浓焰在雾中仍然饱和。
    float visibility = sum.a > 0 ? visibleMass / sum.a : 0;
    sum *= ds * plume.z;
    distortion *= plume.z;
    glow *= plume.z;
    float coverageGlow = max(glow.r, max(glow.g, glow.b));
    if (visibleMass * ds < 0.001 && coverageGlow < 0.001) {
        discard;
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
    float nearest = max(max(texelFetch(SceneDepth, low, 0).r, texelFetch(SceneDepth, high, 0).r),
        max(texelFetch(SceneDepth, ivec2(low.x, high.y), 0).r, texelFetch(SceneDepth, ivec2(high.x, low.y), 0).r));
    if (nearest <= 0.0 || rayScale / (nearest * DepthToW.x + DepthToW.y) >= end) {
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
    light *= visibility;
    alpha *= visibility;
    // 补光在火焰后方，保留金属纹理，并按喷焰透射率衰减。
    if (coverageGlow > 0.0) {
        vec3 metal = texelFetch(SceneColor, ivec2(gl_FragCoord.xy), 0).rgb;
        light += (1.0 - alpha) * (metal * coverageGlow + (1.0 - metal) * glow);
        alpha += (1.0 - alpha) * coverageGlow;
    }
#ifdef VOLUME_DEPTH
    // 代理盒的入口面在燃气前方，不能用它决定喷焰与光柱的前后顺序。
    float distanceToFlame = visibleMass > 0.0 ? depthMoment / visibleMass : end;
    gl_FragDepth = clamp((rayScale / max(distanceToFlame, 0.00001) - DepthToW.y) / DepthToW.x, depth, 1.0);
#endif
    fragColor = vec4(light / alpha, alpha);
}
