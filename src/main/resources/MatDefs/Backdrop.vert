#import "Common/ShaderLib/GLSLCompat.glsllib"

// Corners go straight onto the screen corners at the far depth, so it sits behind everything.
attribute vec3 inPosition;
attribute vec2 inTexCoord;

uniform vec4 m_Crop;
varying vec2 texCoord;

void main() {
    texCoord = inTexCoord * m_Crop.xy + m_Crop.zw;
    gl_Position = vec4(inPosition.xy - 1.0, 1.0, 1.0);
}
