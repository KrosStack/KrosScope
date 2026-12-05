package io.github.krosstack.kscope.analyzer.jni.libraries

import kotlin.test.Test
import kotlin.test.assertEquals

class CMakeLiteralProbeTest {
    @Test
    fun `bracket arguments ignore exactly one opening newline`() {
        val reader = CMakeLibraryReader()
        assertEquals(listOf("checksum"), reader.read("add_library([=[\nchecksum]=] SHARED checksum.c)").map { it.name })
        assertEquals(listOf("checksum"), reader.read("add_library([[\r\nchecksum]] SHARED checksum.c)").map { it.name })
        assertEquals(listOf("\nchecksum"), reader.read("add_library([[\n\nchecksum]] SHARED a.c)").map { it.name })
    }

    @Test
    fun `quoted continuations join the target name without a newline`() {
        val reader = CMakeLibraryReader()
        val unix = "add_library(\"check\\\nsum\" SHARED checksum.c)"
        val windows = "add_library(\"check\\\r\nsum\" SHARED checksum.c)"
        assertEquals(listOf("checksum"), reader.read(unix).map { it.name })
        assertEquals(listOf("checksum"), reader.read(windows).map { it.name })
    }

    @Test
    fun `unquoted escaped newlines are not removed as continuations`() {
        val reader = CMakeLibraryReader()
        val unix = "add_library(check\\\nsum SHARED checksum.c)"
        val windows = "add_library(check\\\r\nsum SHARED checksum.c)"
        assertEquals(listOf("check\nsum"), reader.read(unix).map { it.name })
        assertEquals(listOf("check\r\nsum"), reader.read(windows).map { it.name })
    }
}
