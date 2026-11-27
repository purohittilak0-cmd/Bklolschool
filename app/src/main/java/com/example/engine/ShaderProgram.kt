package com.example.engine

import android.opengl.GLES20

class ShaderProgram {
    val programId: Int
    val aPos: Int
    val aNormal: Int
    val aColor: Int
    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uLightDir: Int
    val uSkyColor: Int
    val uFogColor: Int
    val uSunTint: Int
    val uFogEnd: Int

    init {
        val vertexShaderCode = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPos, 1.0);
                gl_Position = uMvpMatrix * vec4(aPos, 1.0);
                vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vColor = aColor;
                vDist = length(gl_Position.xyz);
            }
        """.trimIndent()

        val fragmentShaderCode = """
            precision mediump float;
            uniform vec3 uLightDir;
            uniform vec3 uSkyColor;
            uniform vec3 uFogColor;
            uniform vec3 uSunTint;
            uniform float uFogEnd;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                vec3 n = normalize(vNormal);
                float ndotl = dot(n, normalize(uLightDir));
                float wrap = clamp(ndotl * 0.5 + 0.5, 0.0, 1.0);
                float toon = mix(0.45, 1.08, smoothstep(0.28, 0.72, wrap));
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(vec3(0.32, 0.30, 0.36), uSkyColor * 0.55, hemi);
                vec3 lit = vColor * (ambient * 0.58 + uSunTint * toon * 0.76);
                float fogFactor = clamp((vDist - 42.0) / max(uFogEnd - 42.0, 20.0), 0.0, 0.85);
                vec3 finalColor = mix(lit, uFogColor, fogFactor);
                gl_FragColor = vec4(finalColor, 1.0);
            }
        """.trimIndent()

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uSkyColor = GLES20.glGetUniformLocation(programId, "uSkyColor")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uSunTint = GLES20.glGetUniformLocation(programId, "uSunTint")
        uFogEnd = GLES20.glGetUniformLocation(programId, "uFogEnd")
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        return shader
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    fun dispose() {
        GLES20.glDeleteProgram(programId)
    }
}
