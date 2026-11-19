// Depth of field: averages SAMPLES points over the circle of confusion in a sunflower pattern.
#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform DEPTHTEXTURE m_DepthTexture;
uniform vec2 g_FrustumNearFar;
// One pixel in UV units.
uniform vec2 m_PixelSize;
// In metres.
uniform float m_FocusDistance;
// Blur radius in pixels at infinity; nearer, it is this times |z - focus| / z.
uniform float m_RadiusScale;
uniform float m_MaxRadius;
varying vec2 texCoord;

// The depth buffer stores a + b / z.
float distanceAt(vec2 uv) {
    float stored = getDepth(m_DepthTexture, uv).r;
    float a = g_FrustumNearFar.y / (g_FrustumNearFar.y - g_FrustumNearFar.x);
    float b = g_FrustumNearFar.y * g_FrustumNearFar.x / (g_FrustumNearFar.x - g_FrustumNearFar.y);
    return b / (stored - a);
}

float blurRadius(float z) {
    return min(m_MaxRadius, m_RadiusScale * abs(z - m_FocusDistance) / z);
}

void main() {
    vec4 centre = getColor(m_Texture, texCoord);
    float centreDistance = distanceAt(texCoord);
    float radius = blurRadius(centreDistance);
    // Under a pixel across already.
    if (radius < 0.5) {
        gl_FragColor = centre;
        return;
    }

    vec3 sum = centre.rgb;
    float total = 1.0;
    for (int i = 0; i < SAMPLES; i++) {
        // Golden angle spreads the points; sqrt fills the disc evenly.
        float share = (float(i) + 0.5) / float(SAMPLES);
        float r = sqrt(share) * radius;
        float angle = float(i) * 2.39996;
        vec2 uv = texCoord + vec2(cos(angle), sin(angle)) * r * m_PixelSize;
        float sampleDistance = distanceAt(uv);
        // Stops a sharp near subject smearing into the blurred background.
        float weight = sampleDistance < centreDistance
                ? clamp(blurRadius(sampleDistance) - r + 1.0, 0.0, 1.0)
                : 1.0;
        sum += getColor(m_Texture, uv).rgb * weight;
        total += weight;
    }
    gl_FragColor = vec4(sum / total, centre.a);
}
