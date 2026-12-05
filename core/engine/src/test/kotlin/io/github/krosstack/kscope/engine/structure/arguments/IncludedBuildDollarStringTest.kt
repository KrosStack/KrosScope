package io.github.krosstack.kscope.engine.structure.arguments

import io.github.krosstack.kscope.engine.structure.StructureScanner
import io.github.krosstack.kscope.engine.structure.StructureWorkspace
import kotlin.test.Test
import kotlin.test.assertEquals

class IncludedBuildDollarStringTest {
    @Test
    fun `a literal dollar in a Kotlin line string names an included build`() {
        assertEquals(listOf("build$-logic"), included("includeBuild(\"build$-logic\")"))
        assertEquals(listOf("build$"), included("includeBuild(\"build$\")"))
        assertEquals(listOf("build$9"), included("includeBuild(\"build$9\")"))
    }

    @Test
    fun `a literal dollar in a Kotlin raw string names an included build`() {
        val quotes = "\"\"\""
        assertEquals(listOf("build$-logic"), included("includeBuild(${quotes}build$-logic$quotes)"))
        assertEquals(listOf("build$"), included("includeBuild(${quotes}build$$quotes)"))
        assertEquals(listOf("build$9"), included("includeBuild(${quotes}build$9$quotes)"))
    }

    @Test
    fun `literal dollars do not hide later Kotlin interpolation`() {
        val quotes = "\"\"\""
        val paths = listOf("build$-\$rootDir", "build$-\${rootDir}", "build$-\$_root", "build$-\$`root-dir`")
        paths.forEach { path ->
            assertEquals(emptyList(), included("includeBuild(\"$path\")"))
            assertEquals(emptyList(), included("includeBuild($quotes$path$quotes)"))
        }
    }

    @Test
    fun `Kotlin interpolation with Unicode identifiers remains unproven`() {
        val quotes = "\"\"\""
        val paths = listOf("build-\$\u00e9", "build-\$\ud801\udc00")
        paths.forEach { path ->
            assertEquals(emptyList(), included("includeBuild(\"$path\")"))
            assertEquals(emptyList(), included("includeBuild($quotes$path$quotes)"))
        }
    }

    @Test
    fun `Groovy single quoted dollars remain literal`() {
        assertEquals(listOf("build-\$rootDir"), included("includeBuild('build-\$rootDir')", "settings.gradle"))
        assertEquals(listOf("build-\$rootDir"), included("includeBuild('''build-\$rootDir''')", "settings.gradle"))
        assertEquals(emptyList(), included("includeBuild(\"build-\$rootDir\")", "settings.gradle"))
    }

    private fun included(script: String, settings: String = "settings.gradle.kts"): List<String> =
        StructureWorkspace().use { workspace ->
            workspace.file(settings, script)
            workspace.file("build$-logic/settings.gradle.kts")
            StructureScanner(4).scan(workspace.root).builds.single { it.directory == "." }.includedBuilds
        }
}
