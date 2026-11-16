#import "Common/ShaderLib/GLSLCompat.glsllib"

// A 2 x 2 quad whose corners are moved straight onto the corners of the screen, at the far end
// of the depth range, so it fills the view behind everything no matter where the camera is.
attribute vec3 inPosition;
attribute vec2 inTexCoord;

uniform vec4 m_Crop;
varying vec2 texCoord;

void main() {
    texCoord = inTexCoord * m_Crop.xy + m_Crop.zw;
    gl_Position = vec4(inPosition.xy - 1.0, 1.0, 1.0);
}
