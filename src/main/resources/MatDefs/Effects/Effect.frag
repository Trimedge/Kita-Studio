// Runs once for every pixel of the finished picture. MODE (set by Effect.j3md) picks the effect;
// the others are left out by the compiler, so each filter only pays for its own effect.
#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform float m_Strength;
uniform vec2 m_Resolution;
uniform vec3 m_ColorScale;
uniform float g_Time;
varying vec2 texCoord;

// Perceived brightness of a colour (green looks brightest, blue darkest).
float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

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
    // Colour grade: exposure (brighter or darker) and white balance (warmer or cooler) in one multiply.
    c *= m_ColorScale;

#elif MODE == 1
    // Dither: only a few brightness levels per colour, with a fixed dot pattern standing in for the rest,
    // like old computer graphics. Stronger means fewer levels.
    float levels = floor(mix(8.0, 2.0, s));
    float threshold = bayer8(pixel) - 0.5;
    c = clamp(floor(c * (levels - 1.0) + threshold + 0.5) / (levels - 1.0), 0.0, 1.0);

#elif MODE == 2
    // Film grain: fine random speckle that changes over time, like grain in film.
    float noise = hash(pixel + fract(g_Time) * 100.0) - 0.5;
    c += noise * 0.3 * s;

#elif MODE == 3
    // Vignette: corners fall off into darkness, drawing the eye to the middle.
    float edge = distance(texCoord, vec2(0.5)) * 1.414;
    c *= mix(1.0, 1.0 - smoothstep(0.35, 1.0, edge), s);

#elif MODE == 4
    // Black and white.
    c = mix(c, vec3(luma(c)), s);

#elif MODE == 5
    // Sepia: the warm brown tone of old photographs.
    vec3 sepia = vec3(dot(c, vec3(0.393, 0.769, 0.189)),
                      dot(c, vec3(0.349, 0.686, 0.168)),
                      dot(c, vec3(0.272, 0.534, 0.131)));
    c = mix(c, sepia, s);

#elif MODE == 6
    // Chromatic aberration: red and blue drift apart towards the edges, like a cheap lens.
    vec2 shift = (texCoord - vec2(0.5)) * 0.015 * s;
    c.r = getColor(m_Texture, texCoord + shift).r;
    c.b = getColor(m_Texture, texCoord - shift).b;

#elif MODE == 7
    // Pixelate: the picture made of big square blocks. Stronger means bigger blocks.
    float block = floor(mix(2.0, 18.0, s));
    vec2 centre = (floor(pixel / block) + 0.5) * block;
    c = getColor(m_Texture, centre / m_Resolution).rgb;

#elif MODE == 8
    // Halftone: printed-newspaper dots, bigger where the picture is darker.
    float cell = floor(mix(4.0, 14.0, s));
    vec2 centre = (floor(pixel / cell) + 0.5) * cell;
    float brightness = luma(getColor(m_Texture, centre / m_Resolution).rgb);
    float radius = cell * 0.62 * sqrt(1.0 - clamp(brightness, 0.0, 1.0));
    float ink = 1.0 - smoothstep(radius - 0.8, radius + 0.8, distance(pixel, centre));
    c = mix(vec3(0.97, 0.96, 0.93), vec3(0.08), ink);

#elif MODE == 9
    // Scanlines: the dark horizontal lines of an old TV screen.
    float line = 0.5 + 0.5 * sin(pixel.y * 3.14159);
    c *= mix(1.0, 0.55 + 0.45 * line, s);

#elif MODE == 10
    // Colour filter: light through coloured glass. Each channel is multiplied by the filter's colour
    // (ColorScale, already brightened so the picture keeps its overall brightness).
    c = mix(c, c * m_ColorScale, s);
#endif

    gl_FragColor = vec4(c, original.a);
}
