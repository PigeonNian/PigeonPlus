#version 150
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 cameraRelative;
out vec3 localPos;
flat out vec3 eye;
flat out vec2 jet;
flat out vec3 plume;
flat out float progress;
flat out float shutdown;
flat out float bound;
flat out int fuel;
flat out ivec2 jetMask;
flat out ivec2 maskSpan;

void main() {
    cameraRelative = Position;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    progress = float(UV2.y & 255) / 255.0;
    bool moving = (UV2.y & 32768) != 0;
    float control = float((UV2.y >> 8) & 127) / 127.0;
    shutdown = moving ? 0.0 : control;
    float power = moving ? control : 1.0;
    // 只改变燃气采样坐标，金属内壁与遮挡图仍按原来的世界尺寸定位。
    plume = vec3(1.0 / (0.78 + 0.22 * power), 1.0 / (0.35 + 0.65 * power), power * (2.0 - power));
    bound = progress < 1.0 ? 3.6 : 1.5;
    // 负长度标记近处的出口面。出口可能在墙后，由片元按场景深度裁剪喷流。
    if (UV0.y < 0) {
        gl_Position.z = -gl_Position.w;
    }
    jet = vec2(UV0.x, abs(UV0.y));
    ivec4 data = ivec4(round(Color * 255));
    int packedCorner = data.r | (data.g << 8) | (data.b << 16);
    // 批次最多容纳 2^14 个 16×16 截面块，高位记录等深区域的对齐跨度。
    jetMask = ivec2(((packedCorner >> 3) & 16383) * 256, (data.a >> 2) * 16);
    maskSpan = ivec2(1 << ((packedCorner >> 17) & 7), 1 << ((packedCorner >> 20) & 7));
    vec3 corner = vec3(packedCorner & 1, (packedCorner >> 1) & 1, (packedCorner >> 2) & 1);
    localPos = vec3((corner.r * 2 - 1) * bound, corner.g * jet.y, (corner.b * 2 - 1) * bound);
    eye = vec3(UV1, UV2.x) / 64.0 + Normal / 128.0;
    fuel = data.a & 3;
}
