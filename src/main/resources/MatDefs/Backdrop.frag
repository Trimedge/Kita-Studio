#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform sampler2D m_ColorMap;
varying vec2 texCoord;

void main() {
    gl_FragColor = texture2D(m_ColorMap, texCoord);
}
