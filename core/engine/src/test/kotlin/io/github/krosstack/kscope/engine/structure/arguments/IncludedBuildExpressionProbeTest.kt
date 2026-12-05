package io.github.krosstack.kscope.engine.structure.arguments

import io.github.krosstack.kscope.engine.structure.StructureScanner
import io.github.krosstack.kscope.engine.structure.StructureWorkspace
import kotlin.test.Test
import kotlin.test.assertEquals

class IncludedBuildExpressionProbeTest {
    @Test
    fun `a multiline computed argument does not declare its literal prefix`() {
        assertEquals(emptyList(), included("includeBuild(\"build-\"\n    .plus(\"logic\"))\n"))
    }

    @Test
    fun `an interpolated argument does not declare its uninterpreted text`() {
        assertEquals(emptyList(), included("includeBuild(\"\$rootDir/build-logic\")\n"))
    }

    @Test
    fun `a literal followed by a closing parenthesis on another line is included`() {
        assertEquals(listOf("build-logic"), included("includeBuild(\n    \"build-logic\"\n)\n"))
    }

    @Test
    fun `a newline before string concatenation does not end an argument`() {
        assertEquals(emptyList(), included("includeBuild(\"build-\"\n    + \"logic\")\n"))
    }

    private fun included(script: String): List<String> = StructureWorkspace().use { workspace ->
        workspace.file("settings.gradle.kts", script)
        workspace.file("build-logic/settings.gradle.kts")
        StructureScanner(4).scan(workspace.root).builds.single { it.directory == "." }.includedBuilds
    }
}
