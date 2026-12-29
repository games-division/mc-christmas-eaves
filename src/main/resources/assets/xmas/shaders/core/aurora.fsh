#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 place;
layout(location = 1) flat in float ribbon;

layout(location = 0) out vec4 fragColor;

const vec3 GREEN = vec3(0.20, 1.00, 0.45);
const vec3 TEAL = vec3(0.15, 0.75, 0.80);
const vec3 VIOLET = vec3(0.80, 0.30, 1.00);

const vec3 RED = vec3(1.00, 0.10, 0.14);
const vec3 WHITE = vec3(0.92, 0.92, 0.96);

// ColorModulator: r is how far it has turned into candy canes, a how bright it is.
void main() {
    float turn = GameTime * 6.2831853;
    // In steps, like everything else in the game.
    float x = floor(place.x * 160.0) / 160.0;
    float y = (floor(place.y * 24.0) + 0.5) / 24.0;
    float rays = 0.55 + 0.25 * sin(x * 61.0 + ribbon * 5.0 + turn * 90.0) + 0.20 * sin(x * 137.0 - ribbon * 3.0 - turn * 140.0);
    float drift = 0.55 + 0.45 * sin(x * 6.0 + ribbon * 1.9 - turn * 17.0);
    float up = smoothstep(0.0, 0.10, y) * pow(1.0 - y, 1.15);
    float ends = 1.0 - smoothstep(0.55, 1.0, abs(place.x));
    vec3 color = mix(mix(GREEN, TEAL, smoothstep(0.10, 0.50, y)), VIOLET, smoothstep(0.32, 0.72, y));
    // Slanting stripes, creeping along; they need steadier light than the rays give, and to last further up.
    vec3 cane = fract(x * 26.0 + y * 1.5 + GameTime * 120.0) < 0.5 ? RED : WHITE;
    color = mix(color, cane, ColorModulator.r);
    rays = mix(rays, 0.65 + 0.25 * rays, ColorModulator.r);
    up = mix(up, smoothstep(0.0, 0.10, y) * pow(1.0 - y, 0.8), ColorModulator.r);
    fragColor = vec4(color, up * ends * rays * drift * ColorModulator.a);
}
