package com.example.game.render

import android.opengl.GLES20

class LitShader {
    val programId: Int
    val uMvp: Int
    val uModel: Int
    val uColor: Int
    val uLightDir: Int
    val uLightColor: Int
    val uFogColor: Int
    val uFogStart: Int
    val uFogEnd: Int
    val uUseTex: Int
    val uTexScale: Int
    val uTexOffset: Int
    val uEmissive: Int
    val uAlpha: Int
    val uSampler: Int
    val uCamPosLoc: Int
    val aPos: Int
    val aNormal: Int
    val aUv: Int

    init {
        // Compute hemisphere lighting, key diffuse, specular, and distance fog per-VERTEX!
        // This dramatically speeds up mobile GPUs while keeping crisp toybox shading.
        val vertexSrc = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uCamPos;
            uniform float uFogStart;
            uniform float uFogEnd;
            uniform float uEmissive;
            uniform vec2 uTexScale;
            uniform vec2 uTexOffset;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            varying vec3 vLight;
            varying vec3 vSpec;
            varying float vFog;
            varying vec2 vUv;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vec3 N = normalize(mat3(uModel) * aNormal);
                vec3 L = normalize(uLightDir);
                vec3 toCam = uCamPos - wp.xyz;
                float dist = length(toCam);
                vec3 V = toCam / max(dist, 0.001);

                float ndl = max(dot(N, L), 0.0);
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.45, 0.43, 0.53), vec3(0.78, 0.82, 0.90), hemi);
                vLight = mix(ambient + uLightColor * (ndl * 0.72), vec3(1.12), uEmissive);

                vec3 H = normalize(L + V);
                float s = max(dot(N, H), 0.0);
                float s2 = s * s;
                float s4 = s2 * s2;
                float spec = s4 * s4 * 0.24 * (1.0 - uEmissive);
                float rimInv = 1.0 - max(dot(N, V), 0.0);
                float rim = rimInv * rimInv * rimInv * 0.14 * (1.0 - uEmissive);
                vSpec = uLightColor * (spec + rim);

                float fogRaw = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 0.001), 0.0, 1.0);
                vFog = fogRaw * (1.0 - uEmissive * 0.65);

                vUv = aUv * uTexScale + uTexOffset;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()

        // Ultra-fast fragment shader: skips texture sampling completely for solid-colored geometry!
        val fragmentSrc = """
            precision mediump float;
            uniform sampler2D uSampler;
            uniform vec3 uColor;
            uniform vec3 uFogColor;
            uniform float uUseTex;
            uniform float uAlpha;
            varying vec3 vLight;
            varying vec3 vSpec;
            varying float vFog;
            varying vec2 vUv;
            void main() {
                vec3 base = uColor;
                if (uUseTex > 0.5) {
                    base *= texture2D(uSampler, vUv).rgb;
                }
                vec3 col = mix(base * vLight + vSpec, uFogColor, vFog);
                gl_FragColor = vec4(col, uAlpha);
            }
        """.trimIndent()

        programId = linkProgram(vertexSrc, fragmentSrc)
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(programId, "uLightColor")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogStart = GLES20.glGetUniformLocation(programId, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(programId, "uFogEnd")
        uUseTex = GLES20.glGetUniformLocation(programId, "uUseTex")
        uTexScale = GLES20.glGetUniformLocation(programId, "uTexScale")
        uTexOffset = GLES20.glGetUniformLocation(programId, "uTexOffset")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
        uSampler = GLES20.glGetUniformLocation(programId, "uSampler")
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
        uCamPosLoc = GLES20.glGetUniformLocation(programId, "uCamPos")
    }
}

class SkyShader {
    val programId: Int
    val uTopColor: Int
    val uBottomColor: Int
    val aPos: Int
    val aNormal: Int
    val aUv: Int

    init {
        val vertexSrc = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPos.xy, 0.999, 1.0);
            }
        """.trimIndent()

        val fragmentSrc = """
            precision mediump float;
            uniform vec3 uTopColor;
            uniform vec3 uBottomColor;
            varying vec2 vUv;
            void main() {
                float t = clamp(1.0 - vUv.y, 0.0, 1.0);
                gl_FragColor = vec4(mix(uBottomColor, uTopColor, t), 1.0);
            }
        """.trimIndent()

        programId = linkProgram(vertexSrc, fragmentSrc)
        uTopColor = GLES20.glGetUniformLocation(programId, "uTopColor")
        uBottomColor = GLES20.glGetUniformLocation(programId, "uBottomColor")
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
    }
}

private fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetShaderInfoLog(shader)
        GLES20.glDeleteShader(shader)
        throw RuntimeException("Shader compile error: $log")
    }
    return shader
}

private fun linkProgram(vertSrc: String, fragSrc: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    val status = IntArray(1)
    GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetProgramInfoLog(prog)
        GLES20.glDeleteProgram(prog)
        throw RuntimeException("Program link error: $log")
    }
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return prog
}
