// Runs once for every pixel of the finished picture. MODE (set by Effect.j3md) picks the effect;
// the others are left out by the compiler, so each filter only pays for its own effect.
#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform float m_Strength;
// The effect's one extra setting (see PostProcessing.shaderParam); each mode says what it means.
uniform float m_Param;
uniform vec2 m_Resolution;
uniform vec3 m_ColorScale;
uniform vec4 m_Tone;
uniform float m_Blacks;
uniform float g_Time;
varying vec2 texCoord;

// Perceived brightness of a colour (green looks brightest, blue darkest).
float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

#if MODE == 0
// The tone sliders, like Lightroom's: t holds contrast, highlights, shadows and whites, each from -1 to 1,
// and blacks is separate. They work on brightness as the eye sees it; the picture here is linear light, so it
// is converted to the eye's scale (gamma 2.2) and back.
vec3 tone(vec3 c, vec4 t, float blacks) {
    vec3 p = pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
    float start = clamp(luma(p), 0.0, 1.0);
    // Whites and Blacks move the ends: which brightness becomes pure white, and which pure black.
    float white = 1.0 - 0.25 * t.w;
    float black = -0.15 * blacks;
    float l = (start - black) / (white - black);
    // Shadows and Highlights bend the dark and bright middle tones (peaks at a third and two thirds),
    // leaving pure black and pure white where they are.
    float m = clamp(l, 0.0, 1.0);
    l += 0.3 * t.z * 6.75 * m * (1.0 - m) * (1.0 - m);
    l += 0.3 * t.y * 6.75 * m * m * (1.0 - m);
    // Contrast: an S-curve around the middle; below zero it flattens gently towards middle grey.
    m = clamp(l, 0.0, 1.0);
    float curve = m * m * (3.0 - 2.0 * m);
    l = t.x >= 0.0 ? mix(l, curve, t.x) : mix(l, 0.5, -0.3 * t.x);
    // Scaling keeps colours as they are; near black there is nothing to scale, so the change is added instead.
    vec3 scaled = p * (l / max(start, 0.0001));
    vec3 added = p + (l - start);
    p = max(mix(added, scaled, smoothstep(0.0, 0.1, start)), vec3(0.0));
    return pow(p, vec3(2.2));
}
#endif

// A cheap repeatable "random" number between 0 and 1 for a position.
float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// Ordered dithering pattern (Bayer matrix): a fixed threshold between 0 and 1 for each pixel,
// built up from 2x2 blocks so neighbouring pixels get very different thresholds.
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
    // Colour grade: exposure (brighter or darker) and white balance (warmer or cooler) in one multiply,
    // then the tone sliders, skipped while they are all at zero.
    c *= m_ColorScale;
    if (m_Tone != vec4(0.0) || m_Blacks != 0.0) {
        c = tone(c, m_Tone, m_Blacks);
    }

#elif MODE == 1
    // Dither: only a few brightness levels per colour, with a fixed dot pattern standing in for the rest,
    // like old computer graphics. Stronger means fewer levels; Param is the pattern's dot size in pixels.
    float levels = floor(mix(8.0, 2.0, s));
    float threshold = bayer8(pixel / m_Param) - 0.5;
    c = clamp(floor(c * (levels - 1.0) + threshold + 0.5) / (levels - 1.0), 0.0, 1.0);

#elif MODE == 2
    // Film grain: fine random speckle that changes over time, like grain in film. Param is the grain size in
    // pixels.
    float noise = hash(floor(pixel / m_Param) + fract(g_Time) * 100.0) - 0.5;
    c += noise * 0.3 * s;

#elif MODE == 3
    // Vignette: corners fall off into darkness, drawing the eye to the middle. Param is how far out from the
    // middle (0 to 1 of the way to a corner) the picture stays clear.
    float edge = distance(texCoord, vec2(0.5)) * 1.414;
    c *= mix(1.0, 1.0 - smoothstep(m_Param, 1.0, edge), s);

#elif MODE == 4
    // Black and white. Param (-1 to 1) acts like a coloured filter on the lens: towards 1 a red filter (reds
    // come out lighter, blue skies darker), towards -1 a blue one; 0 is the eye's own brightness.
    vec3 weights = m_Param >= 0.0
            ? mix(vec3(0.2126, 0.7152, 0.0722), vec3(0.6, 0.35, 0.05), m_Param)
            : mix(vec3(0.2126, 0.7152, 0.0722), vec3(0.05, 0.35, 0.6), -m_Param);
    c = mix(c, vec3(dot(c, weights)), s);

#elif MODE == 5
    // Sepia: the warm brown tone of old photographs.
    vec3 sepia = vec3(dot(c, vec3(0.393, 0.769, 0.189)),
                      dot(c, vec3(0.349, 0.686, 0.168)),
                      dot(c, vec3(0.272, 0.534, 0.131)));
    c = mix(c, sepia, s);
    // Fade (Param, 0 to 1): lifted blacks and softer highlights, like an old print.
    c = c * (1.0 - 0.3 * m_Param) + 0.03 * m_Param;

#elif MODE == 6
    // Chromatic aberration: red and blue drift apart towards the edges, like a cheap lens. Param says how the
    // drift grows from the middle to the corners: 1 evenly, higher keeps it to the edges.
    vec2 fromMiddle = texCoord - vec2(0.5);
    float reach = max(length(fromMiddle) * 1.414, 0.0001);
    vec2 shift = fromMiddle * 0.015 * s * pow(reach, m_Param - 1.0);
    c.r = getColor(m_Texture, texCoord + shift).r;
    c.b = getColor(m_Texture, texCoord - shift).b;

#elif MODE == 7
    // Pixelate: the picture made of big square blocks. Stronger means bigger blocks.
    float block = floor(mix(2.0, 18.0, s));
    vec2 centre = (floor(pixel / block) + 0.5) * block;
    c = getColor(m_Texture, centre / m_Resolution).rgb;

#elif MODE == 8
    // Halftone: printed-newspaper dots, bigger where the picture is darker. Param turns the dot grid (in
    // radians), as printers angle their screens.
    float cell = floor(mix(4.0, 14.0, s));
    mat2 turn = mat2(cos(m_Param), sin(m_Param), -sin(m_Param), cos(m_Param));
    mat2 back = mat2(cos(m_Param), -sin(m_Param), sin(m_Param), cos(m_Param));
    vec2 turned = turn * pixel;
    vec2 spot = (floor(turned / cell) + 0.5) * cell;
    float brightness = luma(getColor(m_Texture, (back * spot) / m_Resolution).rgb);
    float radius = cell * 0.62 * sqrt(1.0 - clamp(brightness, 0.0, 1.0));
    float ink = 1.0 - smoothstep(radius - 0.8, radius + 0.8, distance(turned, spot));
    c = mix(vec3(0.97, 0.96, 0.93), vec3(0.08), ink);

#elif MODE == 9
    // Scanlines: the dark horizontal lines of an old TV screen, Param pixels apart.
    float line = 0.5 + 0.5 * sin(pixel.y * 6.28318 / m_Param);
    c *= mix(1.0, 0.55 + 0.45 * line, s);

#elif MODE == 10
    // Colour filter: light through coloured glass. Each channel is multiplied by the filter's colour
    // (ColorScale, already brightened so the picture keeps its overall brightness).
    c = mix(c, c * m_ColorScale, s);
#endif

    gl_FragColor = vec4(c, original.a);
}
