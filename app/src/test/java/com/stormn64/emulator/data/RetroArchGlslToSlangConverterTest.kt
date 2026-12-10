package com.stormn64.emulator.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RetroArchGlslToSlangConverterTest {

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            if (File(dir, "app/build.gradle.kts").exists()) return dir
            dir = dir.parentFile ?: return@repeat
        }
        return File(System.getProperty("user.dir") ?: ".")
    }

    @Test
    fun convertsBundledDotGlslToValidSlangAndPreset() {
        val repoRoot = resolveRepoRoot()
        val dotGlsl = File(repoRoot, "app/src/main/assets/shaders/dot.glsl")
        assertTrue("dot.glsl must exist in bundled assets", dotGlsl.isFile)

        val slang = RetroArchGlslToSlangConverter.convertGlslSource(dotGlsl.readText(Charsets.UTF_8), "dot")
        assertTrue(slang.contains("#version 450"))
        assertTrue(slang.contains("#pragma stage vertex"))
        assertTrue(slang.contains("#pragma stage fragment"))
        assertTrue(slang.contains("#pragma parameter DOT_GAMMA"))
        assertTrue(slang.contains("float DOT_GAMMA;"))
        assertTrue(slang.contains("params.DOT_GAMMA"))
        assertTrue(slang.contains("FragColor ="))
        assertFalse(slang.contains("uniform sampler2D Texture;"))

        val tmpOut = kotlin.io.path.createTempDirectory("storm_dot_glsl_test").toFile()
        try {
            val preset = RetroArchGlslToSlangConverter.convertGlslFile(dotGlsl, tmpOut)
            assertTrue(preset.isFile)
            assertTrue(File(tmpOut, "dot.slang").isFile)
            val pText = preset.readText(Charsets.UTF_8)
            assertTrue(pText.contains("shaders = \"1\""))
            assertTrue(pText.contains("shader0 = \"dot.slang\""))
        } finally {
            tmpOut.deleteRecursively()
        }
    }

    @Test
    fun convertsMultiPassGlslpPresetAndCompatMacros() {
        val sampleGlsl = """
            #pragma parameter MY_GAIN "Gain" 1.25 0.5 2.0 0.05
            #if defined(VERTEX)
            attribute vec4 VertexCoord;
            attribute vec4 TexCoord;
            uniform mat4 MVPMatrix;
            varying vec2 TEX0;
            void main() {
                gl_Position = MVPMatrix * VertexCoord;
                TEX0 = TexCoord.xy;
            }
            #elif defined(FRAGMENT)
            uniform sampler2D Texture;
            uniform vec2 TextureSize;
            COMPAT_VARYING vec2 TEX0;
            void main() {
                vec3 c = COMPAT_TEXTURE(Texture, TEX0).rgb * MY_GAIN;
                gl_FragColor = vec4(c, 1.0);
            }
            #endif
        """.trimIndent()

        val converted = RetroArchGlslToSlangConverter.convertGlslSource(sampleGlsl, "sample")
        assertTrue(converted.contains("layout(location = 0) out vec2 TEX0;"))
        assertTrue(converted.contains("layout(location = 0) in vec2 TEX0;"))
        assertTrue(converted.contains("params.MY_GAIN"))
        assertTrue(converted.contains("#define COMPAT_TEXTURE(c, d) texture(c, d)"))
        assertTrue(converted.contains("FragColor = vec4(c, 1.0);"))
        assertFalse(converted.contains("#define gl_FragColor FragColor"))

        val compatGlsl = """
            #if __VERSION__ >= 130
            #define COMPAT_VARYING in
            #define FragColor out vec4
            #else
            #define COMPAT_VARYING varying
            #endif
            #ifdef VERTEX
            attribute vec4 VertexCoord;
            attribute vec4 TexCoord;
            uniform mat4 MVPMatrix;
            COMPAT_VARYING vec2 TEX0;
            void main() {
                gl_Position = MVPMatrix * VertexCoord;
                TEX0 = TexCoord.xy;
            }
            #elif defined(FRAGMENT)
            uniform sampler2D Texture;
            COMPAT_VARYING vec2 TEX0;
            out COMPAT_PRECISION vec4 FragColor;
            void main() {
                FragColor = COMPAT_TEXTURE(Texture, TEX0);
            }
            #endif
        """.trimIndent()
        val compatSlang = RetroArchGlslToSlangConverter.convertGlslSource(compatGlsl, "compat")
        assertTrue(compatSlang.contains("layout(location = 0) out vec4 FragColor;"))
        assertTrue(compatSlang.indexOf("out vec4 FragColor;") == compatSlang.lastIndexOf("out vec4 FragColor;"))
        assertTrue(compatSlang.contains("FragColor = COMPAT_TEXTURE(Texture, TEX0);"))
    }
}
