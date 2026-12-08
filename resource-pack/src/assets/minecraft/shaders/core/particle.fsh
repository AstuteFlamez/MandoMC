#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec2 texCoord0;
layout(location = 3) in vec4 vertexColor;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
    #else
    vec4 fogColor = FogColor;
    #endif
    return apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
}

void main() {
    vec4 sprite = texture(Sampler0, texCoord0);
    vec4 tint = vertexColor;
    if (all(lessThan(abs(sprite.gb - vec2(219.0 / 255.0, 11.0 / 255.0)), vec2(2.0 / 255.0)))) {
        sprite.rgb = vec3(sprite.r);
        // Native wire sparks use the red power ramp (zero blue, green at the highest levels).
        if (tint.b < 0.004 && tint.g <= tint.r * 0.23 + 0.004) {
            tint.rgb = tint.r * vec3(1.0, 0.72, 0.24);
        }
    }
    vec4 color = sprite * tint * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
