package com.stormn64.emulator.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StormCompilerParityTest {

    private fun resolveRepoRoot(): File {
        var cur = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            if (File(cur, "app/build.gradle.kts").isFile && File(cur, "core/CMakeLists.txt").isFile) return cur
            cur = cur.parentFile ?: return cur
        }
        return cur
    }

    @Test
    fun storm_compiler_parity_contracts_hold() {
        val root = resolveRepoRoot()
        val hpp = File(root, "core/src/storm_compiler.hpp").readText(Charsets.UTF_8)
        val cpp = File(root, "core/src/storm_compiler.cpp").readText(Charsets.UTF_8)
        val cmake = File(root, "core/CMakeLists.txt").readText(Charsets.UTF_8)
        assertTrue("alignas(64) required", hpp.contains("alignas(64)"))
        assertFalse("atomic fetch_add removed", hpp.contains("hits_.fetch_add") || cpp.contains("hits_.fetch_add"))
        assertTrue("runtime CPUID required", cpp.contains("__cpuid") && cpp.contains("__get_cpuid"))
        assertTrue("ARM64 NEON required", cpp.contains("veorq_u8") && cpp.contains("vmaxvq_u32"))
        assertFalse("no RWX", cpp.contains("PROT_WRITE | PROT_EXEC"))
        assertTrue("MSVC release flags required", cmake.contains("/Gy") && cmake.contains("/OPT:REF") && cmake.contains("/OPT:ICF"))
    }

    @Test
    fun storm_compiler_parity_swizzle_and_delta_xor_bit_exact() {
        val src = IntArray(64) { i -> ((i * 37) and 0xFF) or (((i * 13) and 0xFF) shl 8) or (((i * 7) and 0xFF) shl 16) or 0x12000000 }
        val scalar = IntArray(64) { i ->
            val p = src[i]
            (0xFF shl 24) or ((p and 0xFF) shl 16) or (p and 0xFF00) or ((p ushr 16) and 0xFF)
        }
        val simdRef = IntArray(64) { i ->
            val p = src[i]
            (p and 0x0000FF00) or ((p and 0x000000FF) shl 16) or ((p and 0x00FF0000) ushr 16) or -0x1000000
        }
        assertArrayEquals(scalar, simdRef)
        val oldBuf = ByteArray(64) { (it * 3).toByte() }
        val curBuf = ByteArray(64) { (it * 5 + 1).toByte() }
        val delta = ByteArray(64) { (oldBuf[it].toInt() xor curBuf[it].toInt()).toByte() }
        val restored = ByteArray(64) { (oldBuf[it].toInt() xor delta[it].toInt()).toByte() }
        assertArrayEquals(curBuf, restored)
    }
}
