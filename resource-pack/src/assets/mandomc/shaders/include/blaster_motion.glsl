#include <minecraft:globals.glsl>
#include <mandomc:blaster_poses.glsl>

uniform sampler2D Sampler0;

vec3 rotateBy(vec4 q, vec3 v) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v);
}

// Mirror the CPU display transform in hand space. Only the moving gun and its gauntlet
// have the unfiltered marker tile underneath their artwork in the item atlas.
void animateBlaster(inout vec3 position, inout vec3 normal, inout vec4 tint) {
    ivec3 rgb = ivec3(round(tint.rgb * 255.0));
    if (((rgb.r >> 4) & 7) == 7) return; // includes ordinary white item vertices
    ivec2 size = textureSize(Sampler0, 0);
    ivec2 uv = ivec2(UV0 * vec2(size));
    int id = -1;
    for (int width = 32; width <= 128; width *= 2) {
        ivec2 pixel = uv + ivec2(0, width);
        if (pixel.y >= size.y) break;
        ivec3 marker = ivec3(round(texelFetch(Sampler0, pixel, 0).rgb * 255.0));
        if (marker.r == 7 && marker.g == width + 96 && marker.b >= 1 && marker.b <= poseRotation.length() + supportRig.length()) {
            id = marker.b - 1;
            break;
        }
    }
    if (id < 0) return;
    bool support = id >= poseRotation.length();
    bool swing = false;
    if (support) {
        ivec2 attachment = supportRig[id - poseRotation.length()];
        id = attachment.x;
        swing = attachment.y != 0;
    }
    tint.rgb = vec3(1.0);
    // Batched vertices are camera-relative world coordinates. The arm anchor is in view space.
    position = (ModelViewMat * vec4(position, 1.0)).xyz;
    normal = mat3(ModelViewMat) * normal;
    int data = (rgb.r << 16) | (rgb.g << 8) | rgb.b;
    float time = GameTime * 24000.0;
    float start = float(data & 63) * 0.25 - 8.0;
    int targetId = (data >> 6) & 3;
    float end = targetId == 1 ? 6.0 : targetId == 2 ? -8.0 : 0.0;
    float age = mod(time - float((data >> 8) & 31), 32.0);
    if (age > 24.0) age -= 32.0;
    float duration = max(1.0, abs(end-start));
    float u = clamp(age / duration, 0.0, 1.0);
    float velocity = float(((data >> 20) & 7) - 3) * 0.5;
    float carry = velocity * (age < 0.0 ? age : duration*u*(1.0-u)*(1.0-u));
    float frame = clamp(mix(start, end, smoothstep(0.0, 1.0, u)) + carry, -8.0, 6.0);
    int rig = id / 3;
    int idle = rig * 3;
    int dest = idle + (frame >= 0.0 ? 1 : 2);
    float blend = abs(frame) / (frame >= 0.0 ? 6.0 : 8.0);
    vec4 q0 = poseRotation[idle], q1 = poseRotation[dest];
    vec4 q = normalize(mix(q0, dot(q0, q1) < 0.0 ? -q1 : q1, blend));
    vec3 scale = mix(poseScale[idle], poseScale[dest], blend);
    vec3 offset = mix(poseOffset[idle], poseOffset[dest], blend);
    float kick = 0.0;
    int prior = (data >> 13) & 7;
    float reach = clamp(-frame / 8.0, 0.0, 1.0);
    if (support && prior == 6) {
        float ageFree = mod(time - float((data >> 16) & 15), 16.0);
        reach *= smoothstep(0.0, 6.0, ageFree > 12.0 ? 0.0 : ageFree);
    } else if (prior != 7) {
        float elapsed = mod(time - float((data >> 16) & 15), 16.0);
        if (elapsed > 12.0) elapsed -= 16.0;
        float rise = prior >= 2 ? 1.0 : 2.0;
        float peak = min(5.0, float(prior) + 4.0);
        float v = prior == 0 || prior == 5 ? 0.0 : (data >> 23) == 1 ? -1.0 : 1.0;
        float r = max(0.0, elapsed/rise);
        float carried = v * (elapsed < 0.0 ? elapsed : rise*r*(1.0-r)*(1.0-r));
        kick = elapsed < rise ? clamp(mix(float(prior), peak, smoothstep(0.0, rise, elapsed))+carried,0.0,5.0)
            : peak * (1.0 - smoothstep(rise, rise + 4.0, elapsed));
    }
    // The vanilla arm translation sits outside the authored ItemTransform.
    vec3 anchor = vec3((rig % 4) < 2 ? 0.56 : -0.56, -0.52, -0.72);
    vec4 inverseBase = poseRotation[id] * vec4(-1,-1,-1,1);
    vec3 local = rotateBy(inverseBase, position - anchor - poseOffset[id]) / poseScale[id];
    vec3 posed = rotateBy(q, local * scale) + offset;
    vec2 impulse = gunKick[rig/4] * (kick * 0.25) * (1.0 - 0.55 * max(frame,0.0)/6.0);
    vec4 pitch = vec4(sin(impulse.x * 0.5), 0, 0, cos(impulse.x * 0.5));
    position = anchor + rotateBy(pitch, posed) + vec3(0,0,impulse.y);
    normal = rotateBy(pitch, rotateBy(q, rotateBy(inverseBase, normal)));
    if (support) {
        float hand = sign(anchor.x);
        if (swing) {
            // The pistol leaves this hand free. Swing it around the elbow at render rate.
            vec3 elbow = vec3(-hand * 0.79, -0.76, -0.50);
            float halfAngle = reach * 0.22 * sin(time * (6.2831853 / 12.0));
            vec4 stride = vec4(sin(halfAngle), 0, 0, cos(halfAngle));
            position = elbow + rotateBy(stride, position - elbow);
            position.y -= 0.08 * reach;
            normal = rotateBy(stride, normal);
        }
        // Stow the spare gauntlet below its own side. A reversal retraces this same path.
        position += (1.0 - reach) * vec3(-hand * 0.45, -1.35, 0.0);
    }
    normal = transpose(mat3(ModelViewMat)) * normal;
    position = (inverse(ModelViewMat) * vec4(position, 1.0)).xyz;
}
