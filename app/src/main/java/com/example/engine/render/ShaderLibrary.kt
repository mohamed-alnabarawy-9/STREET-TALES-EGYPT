package com.example.engine.render

import android.opengl.GLES20

class ShaderProgram(vertexSrc: String, fragmentSrc: String) {
    val programId: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
    }

    fun use() = GLES20.glUseProgram(programId)
    fun attr(name: String) = GLES20.glGetAttribLocation(programId, name)
    fun unif(name: String) = GLES20.glGetUniformLocation(programId, name)

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, src)
        GLES20.glCompileShader(id)
        return id
    }
}

object ShaderLibrary {

    const val WORLD_VERTEX = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform vec2 uUvScale;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec2 aUv;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vUv;
        void main() {
            vec4 world = uModel * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal);
            vUv = aUv * uUvScale;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val WORLD_FRAGMENT = """
        precision mediump float;
        uniform sampler2D uTex;
        uniform vec4 uColor;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform vec3 uCamPos;
        uniform float uSpecular;
        uniform float uEmissive;
        uniform float uUseTex;
        uniform float uNightFactor;
        uniform float uWindowGlow;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vUv;
        void main() {
            vec4 texCol = (uUseTex > 0.5) ? texture2D(uTex, vUv) : vec4(1.0);
            vec4 baseCol = texCol * uColor;
            if (baseCol.a < 0.1) discard;

            vec3 N = normalize(vNormal);
            vec3 L = normalize(uSunDir);
            float ndl = max(dot(N, L), 0.0);

            // Soft hemisphere sky/ground ambient bounce
            float hemi = N.y * 0.5 + 0.5;
            vec3 amb = mix(uAmbientColor * 0.65, uAmbientColor * 1.15, hemi);

            // Blinn-Phong specular for metallic cars & glass
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 H = normalize(L + V);
            float spec = pow(max(dot(N, H), 0.0), 28.0) * uSpecular * ndl;

            vec3 lit = baseCol.rgb * (amb + uSunColor * ndl * 0.95) + uSunColor * spec;

            // Night window warm emissive approximation
            if (uWindowGlow > 0.5 && uNightFactor > 0.05) {
                float lum = dot(texCol.rgb, vec3(0.3, 0.59, 0.11));
                float isLitPane = smoothstep(0.58, 0.92, 1.0 - lum) * step(0.15, texCol.b);
                lit += vec3(1.0, 0.72, 0.34) * isLitPane * uNightFactor * 0.42;
            }

            // Explicit emissive (headlights, signs, lamps, lanterns, TV screen)
            lit += baseCol.rgb * uEmissive;

            // Atmospheric distance fog
            float dist = length(uCamPos - vWorldPos);
            float fog = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.65)), 0.0, 1.0);
            vec3 finalCol = mix(lit, uFogColor, fog);
            gl_FragColor = vec4(finalCol, baseCol.a);
        }
    """

    const val SKY_VERTEX = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        varying vec3 vDir;
        void main() {
            vDir = normalize(aPos);
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val SKY_FRAGMENT = """
        precision mediump float;
        uniform vec3 uTopColor;
        uniform vec3 uHorizonColor;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform float uNightFactor;
        uniform float uTime;
        varying vec3 vDir;
        void main() {
            float h = clamp(vDir.y, 0.0, 1.0);
            vec3 col = mix(uHorizonColor, uTopColor, pow(h, 0.55));

            // Glowing sun / moon disc
            float sunDot = max(dot(normalize(vDir), normalize(uSunDir)), 0.0);
            float disc = smoothstep(0.9965, 0.999, sunDot);
            float halo = pow(sunDot, 14.0) * 0.38;
            vec3 discColor = mix(vec3(1.0, 0.92, 0.65), vec3(0.92, 0.95, 1.0), uNightFactor);
            col += discColor * (halo + disc * 1.4);

            // Soft drifting cloud wisps
            float cloudBand = sin(vDir.x * 7.0 + uTime * 0.03) * cos(vDir.z * 5.0 - uTime * 0.02);
            cloudBand = smoothstep(0.18, 0.72, cloudBand) * smoothstep(0.08, 0.35, h) * (1.0 - smoothstep(0.55, 0.92, h));
            vec3 cloudCol = mix(vec3(1.0, 0.93, 0.85), vec3(0.18, 0.22, 0.34), uNightFactor);
            col = mix(col, cloudCol, cloudBand * 0.34);

            // Subtle starry sky at night
            if (uNightFactor > 0.25 && h > 0.14) {
                vec2 starUv = floor(vDir.xz / max(vDir.y, 0.1) * 48.0);
                float hash = fract(sin(dot(starUv, vec2(12.9898, 78.233))) * 43758.5453);
                float star = step(0.994, hash) * (0.6 + 0.4 * sin(uTime * 2.5 + hash * 40.0));
                col += vec3(0.9, 0.94, 1.0) * star * uNightFactor;
            }
            gl_FragColor = vec4(col, 1.0);
        }
    """

    const val WATER_VERTEX = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform float uTime;
        attribute vec3 aPos;
        attribute vec2 aUv;
        varying vec3 vWorldPos;
        varying vec2 vUv;
        void main() {
            vec3 p = aPos;
            p.y += sin(p.x * 0.18 + uTime * 1.6) * 0.10 + cos(p.z * 0.22 + uTime * 1.2) * 0.08;
            vec4 world = uModel * vec4(p, 1.0);
            vWorldPos = world.xyz;
            vUv = aUv;
            gl_Position = uMVP * vec4(p, 1.0);
        }
    """

    const val WATER_FRAGMENT = """
        precision mediump float;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform vec3 uCamPos;
        uniform float uTime;
        uniform float uNightFactor;
        varying vec3 vWorldPos;
        varying vec2 vUv;
        void main() {
            float wave = sin(vWorldPos.x * 0.55 + uTime * 1.9) * cos(vWorldPos.z * 0.45 - uTime * 1.4);
            float ripple = sin(vWorldPos.x * 1.4 - uTime * 2.3) * 0.5 + 0.5;
            vec3 deepCol = mix(vec3(0.05, 0.26, 0.36), vec3(0.02, 0.07, 0.14), uNightFactor);
            vec3 shallowCol = mix(vec3(0.10, 0.45, 0.54), vec3(0.05, 0.14, 0.24), uNightFactor);
            vec3 col = mix(deepCol, shallowCol, wave * 0.5 + 0.5);

            // Specular sun/moon glint across Nile ripples
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 N = normalize(vec3(wave * 0.14, 1.0, ripple * 0.10));
            vec3 H = normalize(normalize(uSunDir) + V);
            float glint = pow(max(dot(N, H), 0.0), 36.0) * 1.1;
            col += uSunColor * glint;

            float dist = length(uCamPos - vWorldPos);
            float fog = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.5)), 0.0, 1.0);
            gl_FragColor = vec4(mix(col, uFogColor, fog), 0.92);
        }
    """
}
