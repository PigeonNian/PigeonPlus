#version 150
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 localPos;
flat out vec3 eye;
flat out vec2 jet;
flat out float progress;
flat out float shutdown;
flat out float bound;
flat out int fuel;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    progress = float(UV2.y & 255) / 255.0;
    shutdown = float(UV2.y >> 8) / 127.0;
    bound = progress < 1.0 ? 3.6 : 1.5;
    localPos = vec3((Color.r * 2.0 - 1.0) * bound, Color.g * UV0.y, (Color.b * 2.0 - 1.0) * bound);
    eye = vec3(UV1, UV2.x) / 64.0 + Normal / 128.0;
    jet = UV0;
    fuel = int(round(Color.a * 255.0));
}
