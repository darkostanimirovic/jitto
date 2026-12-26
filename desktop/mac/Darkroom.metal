#include <metal_stdlib>
#include <CoreImage/CoreImage.h>
using namespace metal;

static inline float luminance(float3 c) {
    return dot(c, float3(0.2126f, 0.7152f, 0.0722f));
}

// Independent, repeatable noise at each film sample. Four centered uniforms
// approximate a normal draw of unit variance, without a full-size noise bitmap.
static inline float noise(uint index) {
    uint4 bits = index + uint4(0, 1, 2, 3) * 0x9e3779b9u;
    bits ^= bits >> 16;
    bits *= 0x7feb352du;
    bits ^= bits >> 15;
    bits *= 0x846ca68bu;
    bits ^= bits >> 16;
    return (dot(float4(bits), float4(1.0f / 4294967296.0f)) - 2) * 1.7320508f;
}

extern "C" { namespace coreimage {
    float4 structure(sample_t source, sample_t local, float strength) {
        float y = max(luminance(source.rgb), 0.0f);
        float mean = max(luminance(local.rgb), 0.0f);
        float difference = log2((y + 0.008f) / (mean + 0.008f));
        // Suppress changes at very strong edges and in the deepest shadows.
        float amount = difference / (1 + 1.6f * difference * difference);
        float gain = exp2(amount * strength * smoothstep(0.0f, 0.025f, y));
        return float4(source.rgb * gain, source.a);
    }

    float4 shape(sample_t source) {
        float3 v = sqrt(clamp(source.rgb, 0.0f, 4.0f));
        return float4(1.3f * v / (v + 0.6f), 1);
    }

    float4 emulsion(sampler image, sampler rms, float scale, float seed, float chroma, destination pixel) {
        float3 c = image.sample(image.coord()).rgb;
        float pos = saturate(luminance(c)) * 255.0f + 0.5f;
        float deviation = rms.sample(rms.transform(float2(pos, 0.5f))).r * scale;
        uint2 xy = uint2(pixel.coord());
        uint key = xy.x + 8192u * xy.y + uint(seed) * 0x8da6b343u;
        float3 n = float3(noise(key));
        if (chroma > 0) {
            float3 dyes = float3(noise(key+0x1010101u), noise(key+0x2020202u), noise(key+0x3030303u));
            n += chroma * (dyes - luminance(dyes));
        }
        return float4(saturate(c + n * deviation), 1);
    }
}}
