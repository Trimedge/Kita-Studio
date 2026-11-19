// MODE picks the effect at compile time, so each filter only pays for its own.
#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform float m_Strength;
uniform float m_Param;
uniform vec2 m_Resolution;
uniform vec3 m_ColorScale;
uniform vec4 m_Tone;
uniform float m_Blacks;
uniform float g_Time;
#if MODE == 11
uniform sampler3D m_Lut;
uniform float m_LutSize;
uniform vec3 m_LutMin;
uniform vec3 m_LutMax;
#endif
varying vec2 texCoord;

// Rec. 709 luminance.
float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

// The picture is linear light, but the eye judges steps in gamma 2.2; effects that set how dark
// or how speckled things look work there, or they vanish in the highlights and crush the shadows.
vec3 toGamma(vec3 c) {
    return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
}
vec3 toLinear(vec3 p) {
    return pow(max(p, vec3(0.0)), vec3(2.2));
}

#if MODE == 0
// t = contrast, highlights, shadows, whites (-1 to 1).
vec3 tone(vec3 c, vec4 t, float blacks) {
    vec3 p = toGamma(c);
    float start = clamp(luma(p), 0.0, 1.0);
    float white = 1.0 - 0.25 * t.w;
    float black = -0.15 * blacks;
    float l = (start - black) / (white - black);
    // Peaks at a third and two thirds; pure black and white stay put.
    float m = clamp(l, 0.0, 1.0);
    l += 0.3 * t.z * 6.75 * m * (1.0 - m) * (1.0 - m);
    l += 0.3 * t.y * 6.75 * m * m * (1.0 - m);
    // Below zero, flattens towards middle grey.
    m = clamp(l, 0.0, 1.0);
    float curve = m * m * (3.0 - 2.0 * m);
    l = t.x >= 0.0 ? mix(l, curve, t.x) : mix(l, 0.5, -0.3 * t.x);
    // Near black there is nothing to scale, so the change is added instead.
    vec3 scaled = p * (l / max(start, 0.0001));
    vec3 added = p + (l - start);
    p = max(mix(added, scaled, smoothstep(0.0, 0.1, start)), vec3(0.0));
    return toLinear(p);
}
#endif

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// Bayer matrix thresholds in 0..1.
float bayer2(vec2 a) {
    a = floor(a);
    return fract(a.x / 2.0 + a.y * a.y * 0.75);
}
float bayer4(vec2 a) {
    return bayer2(0.5 * a) * 0.25 + bayer2(a);
}
float bayer8(vec2 a) {
    return bayer4(0.5 * a) * 0.25 + bayer2(a);
}

void main() {
    vec4 original = getColor(m_Texture, texCoord);
    vec3 c = original.rgb;
    float s = m_Strength;
    vec2 pixel = texCoord * m_Resolution;

#if MODE == 0
    // Exposure and white balance in one multiply; tone skipped while all zero.
    c *= m_ColorScale;
    if (m_Tone != vec4(0.0) || m_Blacks != 0.0) {
        c = tone(c, m_Tone, m_Blacks);
    }

#elif MODE == 1
    // Param = dot size in pixels.
    float levels = floor(mix(8.0, 2.0, s));
    float threshold = bayer8(pixel / m_Param) - 0.5;
    vec3 p = clamp(floor(toGamma(c) * (levels - 1.0) + threshold + 0.5) / (levels - 1.0), 0.0, 1.0);
    c = toLinear(p);

#elif MODE == 2
    // Param = grain size in pixels.
    float noise = hash(floor(pixel / m_Param) + fract(g_Time) * 100.0) - 0.5;
    c = toLinear(toGamma(c) + noise * 0.3 * s);

#elif MODE == 3
    // Param = clear share of the way to a corner (0 to 1).
    float edge = distance(texCoord, vec2(0.5)) * 1.414;
    c *= pow(mix(1.0, 1.0 - smoothstep(m_Param, 1.0, edge), s), 2.2);

#elif MODE == 4
    // Param -1 to 1: towards 1 a red filter, towards -1 a blue one; 0 is plain luminance.
    vec3 weights = m_Param >= 0.0
            ? mix(vec3(0.2126, 0.7152, 0.0722), vec3(0.6, 0.35, 0.05), m_Param)
            : mix(vec3(0.2126, 0.7152, 0.0722), vec3(0.05, 0.35, 0.6), -m_Param);
    c = mix(c, vec3(dot(c, weights)), s);

#elif MODE == 5
    vec3 sepia = vec3(dot(c, vec3(0.393, 0.769, 0.189)),
                      dot(c, vec3(0.349, 0.686, 0.168)),
                      dot(c, vec3(0.272, 0.534, 0.131)));
    c = mix(c, sepia, s);
    // Fade (Param 0 to 1): lifted blacks and softer highlights.
    c = c * (1.0 - 0.3 * m_Param) + 0.03 * m_Param;

#elif MODE == 6
    // Chromatic aberration; Param = falloff exponent: 1 even, higher keeps it to the edges.
    vec2 fromMiddle = texCoord - vec2(0.5);
    float reach = max(length(fromMiddle) * 1.414, 0.0001);
    vec2 shift = fromMiddle * 0.03 * s * pow(reach, m_Param - 1.0);
    c.r = getColor(m_Texture, texCoord + shift).r;
    c.b = getColor(m_Texture, texCoord - shift).b;

#elif MODE == 7
    float block = floor(mix(2.0, 18.0, s));
    vec2 centre = (floor(pixel / block) + 0.5) * block;
    c = getColor(m_Texture, centre / m_Resolution).rgb;

#elif MODE == 8
    // Halftone; Param = screen angle in radians.
    float cell = floor(mix(4.0, 14.0, s));
    mat2 turn = mat2(cos(m_Param), sin(m_Param), -sin(m_Param), cos(m_Param));
    mat2 back = mat2(cos(m_Param), -sin(m_Param), sin(m_Param), cos(m_Param));
    vec2 turned = turn * pixel;
    vec2 spot = (floor(turned / cell) + 0.5) * cell;
    float brightness = luma(toGamma(getColor(m_Texture, (back * spot) / m_Resolution).rgb));
    float radius = cell * 0.62 * sqrt(1.0 - clamp(brightness, 0.0, 1.0));
    float ink = 1.0 - smoothstep(radius - 0.8, radius + 0.8, distance(turned, spot));
    c = toLinear(mix(vec3(0.97, 0.96, 0.93), vec3(0.08), ink));

#elif MODE == 9
    // Param = line spacing in pixels.
    float line = 0.5 + 0.5 * sin(pixel.y * 6.28318 / m_Param);
    c *= pow(mix(1.0, 0.55 + 0.45 * line, s), 2.2);

#elif MODE == 10
    // ColorScale is pre-brightened so overall brightness is kept.
    c = mix(c, c * m_ColorScale, s);

#elif MODE == 11
    // .cube looks are made for gamma-encoded pictures; the half-step inset hits the table's
    // corner values exactly, and the texture's filtering blends between steps.
    vec3 inRange = clamp((toGamma(c) - m_LutMin) / (m_LutMax - m_LutMin), 0.0, 1.0);
    vec3 cell = (inRange * (m_LutSize - 1.0) + 0.5) / m_LutSize;
    c = mix(c, toLinear(texture3D(m_Lut, cell).rgb), s);
#endif

    gl_FragColor = vec4(c, original.a);
}
