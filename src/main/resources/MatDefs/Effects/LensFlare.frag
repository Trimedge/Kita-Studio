// Lens flare from the studio lights (positions and colours come from LensFlareFilter). Drawn with shapes, not
// by sampling the picture, so it costs little and works for lights just outside the frame.
#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform float m_Strength;
uniform float m_Aspect;
// Multipliers for the ghosts and the streak (the Ghosts and Streak settings), 1 for the standard look.
uniform float m_Ghosts;
uniform float m_Streak;
uniform int m_Count;
uniform vec4 m_Sources[8];
uniform vec4 m_Tints[8];
varying vec2 texCoord;

// A ghost: the lens's opening reflected between its glass surfaces, a soft disc with a brighter rim. It sits on
// the line from the light through the middle of the picture, at `along` times the light's offset (negative is
// across the middle).
vec3 ghost(vec2 p, vec2 light, float along, float radius, vec3 tint) {
    float d = distance(p, light * along);
    float disc = 1.0 - smoothstep(radius * 0.8, radius, d);
    float rim = smoothstep(radius * 0.6, radius * 0.95, d) * disc;
    return tint * (disc * 0.6 + rim * 0.8);
}

void main() {
    vec4 original = getColor(m_Texture, texCoord);
    vec2 stretch = vec2(m_Aspect, 1.0);
    // Measured in picture heights from the middle, so circles stay round on wide pictures.
    vec2 p = (texCoord - 0.5) * stretch;
    vec3 flare = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        if (i >= m_Count) {
            break;
        }
        vec2 light = (m_Sources[i].xy - 0.5) * stretch;
        vec3 colour = m_Tints[i].rgb * m_Sources[i].z;
        vec2 offset = p - light;
        float d = length(offset);
        // The light's own glow: a bright core, a wide soft halo and a thin horizontal streak.
        float glow = exp(-d * 60.0) + 0.12 * exp(-d * 9.0)
                + 0.18 * m_Streak * exp(-abs(offset.y) * 140.0) * exp(-abs(offset.x) * 3.0);
        flare += colour * glow;
        // Ghosts in the tints coated lens glass gives them: amber, teal, green and violet.
        vec3 ghosts = ghost(p, light, -0.3, 0.05, vec3(1.0, 0.65, 0.3))
                + ghost(p, light, -0.65, 0.09, vec3(0.35, 0.8, 1.0))
                + ghost(p, light, -1.05, 0.035, vec3(0.6, 1.0, 0.5))
                + ghost(p, light, 0.45, 0.04, vec3(0.9, 0.5, 1.0))
                + ghost(p, light, -1.5, 0.14, vec3(0.5, 0.6, 1.0));
        flare += colour * ghosts * 0.12 * m_Ghosts;
        // Veiling glare: light scattered inside the lens lifts the darks a little (the picture is linear light
        // here, so even a small amount shows clearly in the shadows).
        flare += colour * 0.004;
    }
    gl_FragColor = vec4(original.rgb + flare * m_Strength * 2.0, original.a);
}
