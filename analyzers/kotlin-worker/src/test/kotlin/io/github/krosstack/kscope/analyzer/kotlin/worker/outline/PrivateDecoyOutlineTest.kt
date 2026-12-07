package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PrivateDecoyOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `an unresolved import never selects a private or unrelated decoy`() {
        val plugin = fixture.ofSourceTexts(
            mapOf(
                "ConventionPlugin.kt" to """
                    package acme
                    import external.configure
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { configure(target) }
                    }
                """.trimIndent(),
                "Hidden.kt" to """
                    package hidden
                    private fun configure(project: Project) { project.plugins.apply("hidden") }
                """.trimIndent(),
                "Unrelated.kt" to """
                    package unrelated
                    fun configure(project: Project) { project.plugins.apply("java") }
                """.trimIndent(),
            ),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val call = plugin.apply.single { it.name == "configure" }

        assertEquals(false, call.inlined)
        assertEquals(emptyList(), call.body)
        assertEquals(listOf("configure"), plugin.notInlined)
    }

    @Test
    fun `a private helper in another file does not hide the callers helper`() {
        val plugin = fixture.ofSourceTexts(
            mapOf(
                "ConventionPlugin.kt" to """
                    package acme
                    private fun configure(project: Project) { project.plugins.apply("java") }
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { configure(target) }
                    }
                """.trimIndent(),
                "Hidden.kt" to """
                    package hidden
                    private fun configure(project: Project) { project.plugins.apply("hidden") }
                """.trimIndent(),
            ),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val call = plugin.apply.single { it.name == "configure" }

        assertEquals(true, call.inlined)
        assertEquals(listOf("val", "apply"), call.body.map { it.name })
        assertEquals(listOf("java"), call.body.last().literals())
        assertEquals(emptyList(), plugin.notInlined)
    }
}
