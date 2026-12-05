package io.github.krosstack.kscope.service.diagram

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.OpenOptions
import io.github.krosstack.kscope.service.ScanLevel
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class StructureUseCaseTest {
    @Test
    fun `the service accepts a group with or without its colon and preserves its boundary counts`() {
        scanned { scope ->
            for (name in listOf("core", ":core")) {
                val request = DiagramRequest(DiagramKind.MODULES, name, depth = 0)
                val result = assertIs<DiagramResult.Built>(scope.diagram(request)).diagram
                assertEquals(DiagramBuilder(scope.graph()).build(request), scope.diagram(request))
                assertEquals(setOf(":core:api", ":core:base"), result.nodes.map { it.label }.toSet())
                assertEquals(2, result.omitted.intoGroup)
            }
        }
    }

    @Test
    fun `the service forwards every structural drawing option to the builder`() {
        scanned { scope ->
            for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
                for (flags in 0..7) {
                    val request = DiagramRequest(
                        kind,
                        withTests = flags and 1 != 0,
                        withShortcuts = flags and 2 != 0,
                        withUnresolved = flags and 4 != 0,
                    )
                    assertEquals(DiagramBuilder(scope.graph()).build(request), scope.diagram(request), "$kind $flags")
                }
            }
            val complete = DiagramRequest(
                DiagramKind.MODULES,
                withTests = true,
                withShortcuts = true,
                withUnresolved = true,
            )
            val diagram = assertIs<DiagramResult.Built>(scope.diagram(complete)).diagram
            assertTrue(diagram.edges.any { it.isShortcut })
            assertTrue(diagram.edges.any { it.isTest })
            assertTrue(diagram.reasons.isNotEmpty())
        }
    }

    private fun <T> scanned(block: (KrosScope) -> T): T {
        val root = Files.createTempDirectory("kscope-structure-api")
        try {
            write(root, "settings.gradle.kts", "include(\":app\", \":core:api\", \":core:base\", \":testkit\")\n")
            write(
                root,
                "app/build.gradle.kts",
                "dependencies {\n" +
                    "    implementation(project(\":core:api\"))\n" +
                    "    implementation(project(\":core:base\"))\n" +
                    "    testImplementation(project(\":testkit\"))\n" +
                    "    implementation(project(\":missing\"))\n}\n",
            )
            write(root, "core/api/build.gradle.kts", "dependencies { implementation(project(\":core:base\")) }\n")
            write(root, "core/base/build.gradle.kts", "")
            write(root, "testkit/build.gradle.kts", "")
            for (module in listOf("app", "core/api", "core/base", "testkit")) {
                write(root, "$module/src/main/kotlin/Marker.kt", "class Marker\n")
            }
            return KrosScope.open(root, OpenOptions(level = ScanLevel.SYNTAX)).use { scope ->
                scope.scan()
                block(scope)
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun write(root: Path, relative: String, text: String) {
        val file = root.resolve(relative)
        Files.createDirectories(file.parent)
        Files.writeString(file, text)
    }
}
