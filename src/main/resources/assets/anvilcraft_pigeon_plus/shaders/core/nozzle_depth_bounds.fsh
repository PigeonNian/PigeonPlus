#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:oit_common.glsl>

uniform sampler2D InSampler;
uniform sampler2D InDepthSampler;
uniform sampler2D OpaqueDepth;
layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    if (texelFetch(InSampler, pixel, 0).a <= 0.0) {
        discard;
    }
    float flame = texelFetch(InDepthSampler, pixel, 0).r;
    float distanceToFlame = deviceToLinearDepth(flame);
    // 前两项决定透明分层，后两项决定后续绘制的遮挡。即使焰心饱和也不能挡住建筑预览。
    fragColor = vec4(-distanceToFlame, distanceToFlame, texelFetch(OpaqueDepth, pixel, 0).r, 0.0);
    gl_FragDepth = flame;
}
