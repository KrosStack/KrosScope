package io.github.krosstack.kscope.service.map

import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.NotIndexedException
import io.github.krosstack.kscope.service.indexRevision
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ScannedWorkspaceMapTest {
    private fun inWorkspace(block: (Path) -> Unit) {
        val root = Files.createTempDirectory("kscope-map")
        try {
            Files.writeString(root.resolve("settings.gradle.kts"), "include(\":lib\")\n")
            val sources = Files.createDirectories(root.resolve("lib/src/main/kotlin"))
            Files.writeString(root.resolve("lib/build.gradle.kts"), "")
            Files.writeString(sources.resolve("Lib.kt"), "class Lib {\n    fun greet() = \"hello\"\n}\n")
            Files.writeString(sources.resolve("Use.kt"), "class Use {\n    fun go() = Lib().greet()\n}\n")
            block(root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `a workspace that was never scanned has no map`() {
        inWorkspace { root ->
            KrosScope.open(root).use { service ->
                assertFailsWith<NotIndexedException> { service.workspaceMap() }
            }
        }
    }

    @Test
    fun `the map of a scanned workspace holds its modules files and symbols`() {
        inWorkspace { root ->
            KrosScope.open(root).use { service ->
                service.scan()
                val map = service.workspaceMap()
                val labels = map.overview.nodes.map { it.label }

                assertTrue(":lib" in labels)
                assertTrue("Lib.kt" in labels)
                assertTrue(map.overview.nodes.sumOf { it.symbols } >= 4)
                assertEquals(map.overview, service.workspaceMap().overview)
            }
        }
    }

    @Test
    fun `the revision of the index grows when a scan changes it`() {
        inWorkspace { root ->
            KrosScope.open(root).use { service ->
                service.scan()
                val before = service.indexRevision()

                service.scan()

                assertTrue(service.indexRevision() > before)
            }
        }
    }
}
