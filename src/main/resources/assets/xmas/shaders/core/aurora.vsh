#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

// x: along the ribbon, -1 to 1; y: 0 at its foot, 1 at its top; z: which ribbon
layout(location = 0) in vec3 Position;

layout(location = 0) out vec2 place;
layout(location = 1) flat out float ribbon;

void main() {
    // Game time runs from 0 to 1 over 20 minutes, so whole numbers of turns join up.
    float turn = GameTime * 6.2831853;
    float x = Position.x;
    float n = Position.z;
    float sway = 16.0 * sin(x * 4.0 + n * 2.1 + turn * 13.0)
            + 7.0 * sin(x * 9.0 - n * 1.3 - turn * 21.0)
            + 2.5 * sin(x * 23.0 + n + turn * 34.0);
    float foot = 34.0 + 5.0 * sin(x * 3.0 + n * 1.7 + turn * 8.0);
    float height = 38.0 + 11.0 * sin(x * 5.0 - n * 2.3 + turn * 11.0);
    vec3 at = vec3(x * 170.0, foot + Position.y * height, (n - 1.5) * 58.0 + sway);
    gl_Position = ProjMat * ModelViewMat * vec4(at, 1.0);
    place = Position.xy;
    ribbon = n;
}
