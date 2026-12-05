package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplicitReceiverOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `an explicit receiver does not follow a top level non extension decoy`() {
        val plugin = pluginCalling("this.setup(target)")
        val call = plugin.apply.single { it.name == "setup" }

        assertEquals(false, call.inlined)
        assertEquals(emptyList(), call.body)
        assertEquals(emptyList(), (plugin.apply + call.body).named("apply").flatMap { it.literals() })
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    @Test
    fun `a call without an explicit receiver still follows a top level function`() {
        val plugin = pluginCalling("setup(target)")
        val call = plugin.apply.single { it.name == "setup" }

        assertEquals(true, call.inlined)
        assertEquals(listOf("java"), call.body.single { it.name == "apply" }.literals())
        assertEquals(emptyList(), plugin.notInlined)
    }

    @Test
    fun `an explicit receiver still follows a top level extension function`() {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                package acme
                import org.gradle.api.Plugin
                import org.gradle.api.Project

                fun Project.configureX() { plugins.apply("java") }

                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) {
                        with(target) { this.configureX() }
                    }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val call = plugin.apply.single { it.name == "configureX" }

        assertEquals(true, call.inlined)
        assertEquals(listOf("java"), call.body.single { it.name == "apply" }.literals())
        assertEquals(emptyList(), plugin.notInlined)
    }

    private fun pluginCalling(call: String): PluginClassOutline = fixture.ofSourceTexts(
        "ConventionPlugin.kt" to """
            package acme
            import external.BasePlugin
            import org.gradle.api.Plugin
            import org.gradle.api.Project

            fun setup(project: Project) { project.plugins.apply("java") }

            class ConventionPlugin : BasePlugin(), Plugin<Project> {
                override fun apply(target: Project) { $call }
            }
        """.trimIndent(),
    ).getValue("ConventionPlugin.kt").pluginClasses.single()
}
