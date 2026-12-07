package io.github.krosstack.kscope.semantic.worker.runtime

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowsRuntimeCheckTest {
    @Test
    fun `versions below 14_40 refuse before inference with both remedies`() {
        val result = WindowsRuntimeCheck.decide("jdk home", RuntimeVersion(14, 39, 99999, 0))
        assertFalse(result.allowed)
        assertTrue(result.detail.contains("jdk home"))
        assertTrue(result.detail.contains("14.39.99999.0"))
        assertTrue(result.detail.contains("14.40.0.0"))
        assertTrue(result.detail.contains("redistributable") && result.detail.contains("precedence"))
    }

    @Test
    fun `threshold and newer file versions are accepted`() {
        val versions = listOf(
            RuntimeVersion(14, 40, 0, 0),
            RuntimeVersion(14, 44, 35211, 0),
            RuntimeVersion(15, 0, 0, 0),
        )
        assertTrue(versions.all { WindowsRuntimeCheck.decide("jdk", it).allowed })
    }

    @Test
    fun `unreadable version proceeds with uncertainty rather than an invented version`() {
        val result = WindowsRuntimeCheck.decide("jdk", null)
        assertTrue(result.allowed)
        assertEquals(
            "C++ runtime version unresolved for JVM home jdk; proceeding without a compatibility verdict.",
            result.detail,
        )
    }

    @Test
    fun `loaded DLL takes precedence over the JVM bin copy`() {
        val inspected = mutableListOf<String>()
        val reader = WindowsRuntimeVersion({ RuntimeModule.Loaded("loaded dll") }) {
            inspected += it
            RuntimeVersion(14, 39, 0, 0)
        }
        assertFalse(WindowsRuntimeCheck.decide("jdk", reader.read("jdk")).allowed)
        assertEquals(listOf("loaded dll"), inspected)
    }

    @Test
    fun `unloaded DLL falls back to JVM bin and unreadable loaded path never does`() {
        val inspected = mutableListOf<String>()
        val version = { path: String ->
            inspected.add(path)
            RuntimeVersion(14, 44, 0, 0)
        }
        WindowsRuntimeVersion({ RuntimeModule.Missing }, version).read("jdk")
        val unreadable = WindowsRuntimeVersion({ RuntimeModule.Unreadable }, version).read("jdk")
        assertEquals(null, unreadable)
        assertEquals(listOf(Path.of("jdk", "bin", "msvcp140.dll").toString()), inspected)
    }
}
