package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RedundantImportOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `explicit and star imports do not make one helper ambiguous`() {
        val plugin = pluginWith("conventions", "import conventions.setup\nimport conventions.*")

        assertResolved(plugin)
    }

    @Test
    fun `an explicit import of a same package helper does not make it ambiguous`() {
        val plugin = pluginWith("acme", "import acme.setup")

        assertResolved(plugin)
    }

    private fun pluginWith(packageName: String, imports: String): PluginClassOutline = fixture.ofSourceTexts(
        "Helpers.kt" to """
            package $packageName
            fun setup(project: Project) { project.plugins.apply("java") }
        """.trimIndent(),
        "ConventionPlugin.kt" to """
            package acme
            $imports
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent(),
    ).getValue("ConventionPlugin.kt").pluginClasses.single()

    private fun assertResolved(plugin: PluginClassOutline) {
        val setup = plugin.apply.single { it.name == "setup" }

        assertEquals(true, setup.inlined)
        assertEquals(listOf("val", "apply"), setup.body.map { it.name })
        assertEquals(listOf("java"), setup.body.last().literals())
        assertEquals(emptyList(), plugin.notInlined)
    }
}
