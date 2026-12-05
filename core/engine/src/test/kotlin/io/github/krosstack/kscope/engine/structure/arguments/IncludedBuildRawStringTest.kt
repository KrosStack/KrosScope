package io.github.krosstack.kscope.engine.structure.arguments

import io.github.krosstack.kscope.engine.structure.StructureScanner
import io.github.krosstack.kscope.engine.structure.StructureWorkspace
import kotlin.test.Test
import kotlin.test.assertEquals

class IncludedBuildRawStringTest {
    @Test
    fun `Kotlin raw backslashes name an included build just as forward slashes do`() {
        val quotes = "\"\"\""
        assertEquals(listOf("build-logic/plugins"), included("includeBuild(${quotes}build-logic\\plugins$quotes)"))
        assertEquals(listOf("build-logic/plugins"), included("includeBuild(${quotes}build-logic/plugins$quotes)"))
    }

    @Test
    fun `backslashes in escaped literals remain unproven`() {
        val quotes = "\"\"\""
        assertEquals(emptyList(), included("includeBuild(\"build-logic\\plugins\")"))
        assertEquals(emptyList(), included("includeBuild(${quotes}build-logic\\plugins$quotes)", "settings.gradle"))
        assertEquals(emptyList(), included("includeBuild('''build-logic\\plugins''')", "settings.gradle"))
    }

    @Test
    fun `interpolation in a Kotlin raw string remains unproven`() {
        val quotes = "\"\"\""
        assertEquals(emptyList(), included("includeBuild(${quotes}\$rootDir/build-logic$quotes)"))
    }

    private fun included(script: String, settings: String = "settings.gradle.kts"): List<String> =
        StructureWorkspace().use { workspace ->
            workspace.file(settings, script)
            workspace.file("build-logic/plugins/settings.gradle.kts")
            StructureScanner(4).scan(workspace.root).builds.single { it.directory == "." }.includedBuilds
        }
}
