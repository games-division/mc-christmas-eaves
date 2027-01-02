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
    float rays = 0.55 + 0.25 * sin(x * 61.0 + ribbon * 5.0 - turn * 90.0) + 0.20 * sin(x * 137.0 - ribbon * 3.0 - turn * 140.0); // running towards the village
    float drift = 0.55 + 0.45 * sin(x * 6.0 + ribbon * 1.9 - turn * 17.0);
    float up = smoothstep(0.0, 0.10, y) * pow(1.0 - y, 1.15);
    float ends = (1.0 - smoothstep(0.80, 1.0, place.x)) * smoothstep(-1.0, -0.45, place.x) * mix(0.75, 1.25, smoothstep(-0.4, 0.8, place.x));
    vec3 color = mix(mix(GREEN, TEAL, smoothstep(0.10, 0.50, y)), VIOLET, smoothstep(0.32, 0.72, y));
    // Candy canes: slanting bands that melt into each other, with green in places. The rays and gaps stay as they are.
    float band = 0.5 + 0.5 * sin((x * 17.0 + y * 0.9 + GameTime * 80.0) * 6.2831853);
    vec3 cane = mix(RED, WHITE, smoothstep(0.25, 1.0, band) * 0.85);
    float leaf = smoothstep(0.35, 0.90, sin(x * 11.0 + ribbon * 2.7 + turn * 9.0));
    cane = mix(cane, GREEN, leaf * (1.0 - 0.6 * band));
    color = mix(color, cane, ColorModulator.r);
    // White and red carry further than violet, so they have to fade sooner.
    up *= mix(1.0, 1.25 * (1.0 - smoothstep(0.15, 0.95, y)), ColorModulator.r);
    fragColor = vec4(color, up * ends * rays * drift * ColorModulator.a);
}
