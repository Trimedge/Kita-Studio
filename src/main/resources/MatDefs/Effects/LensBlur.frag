// Depth of field. Each pixel is blurred into a disc as wide as a real lens would blur it at that distance
// (the circle of confusion), by averaging SAMPLES points spread over the disc in a sunflower pattern.
#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform DEPTHTEXTURE m_DepthTexture;
uniform vec2 g_FrustumNearFar;
// One pixel, as a share of the picture's width and height.
uniform vec2 m_PixelSize;
// In metres.
uniform float m_FocusDistance;
// The blur radius in pixels at an infinite distance; nearer, it is this times |z - focus| / z.
uniform float m_RadiusScale;
// The largest radius in pixels.
uniform float m_MaxRadius;
varying vec2 texCoord;

// The depth buffer stores a + b / z; turn it back into metres from the camera.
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
    // Sharp enough already: one pixel or less across.
    if (radius < 0.5) {
        gl_FragColor = centre;
        return;
    }

    vec3 sum = centre.rgb;
    float total = 1.0;
    for (int i = 0; i < SAMPLES; i++) {
        // The golden angle spreads the points evenly; the square root fills the disc evenly, not just its middle.
        float share = (float(i) + 0.5) / float(SAMPLES);
        float r = sqrt(share) * radius;
        float angle = float(i) * 2.39996;
        vec2 uv = texCoord + vec2(cos(angle), sin(angle)) * r * m_PixelSize;
        float sampleDistance = distanceAt(uv);
        // A nearer point only reaches this pixel if its own blur is that wide: this stops a sharp subject from
        // smearing into the blurred background around it.
        float weight = sampleDistance < centreDistance
                ? clamp(blurRadius(sampleDistance) - r + 1.0, 0.0, 1.0)
                : 1.0;
        sum += getColor(m_Texture, uv).rgb * weight;
        total += weight;
    }
    gl_FragColor = vec4(sum / total, centre.a);
}
