package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class StarProjectedPluginOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() = fixture.close()

    @Test
    fun `a star projected Plugin target retains its apply body`() {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                import org.gradle.api.Plugin
                import org.gradle.api.Project
                class Box<T>(val project: Project)
                class ConventionPlugin : Plugin<Box<*>> {
                    override fun apply(target: Box<*>) { target.project.plugins.apply("java") }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()

        assertEquals(listOf("val", "apply"), plugin.apply.map { it.name })
        assertEquals(listOf("java"), plugin.apply.single { it.name == "apply" }.literals())
    }

    @Test
    fun `a star projected Plugin target does not match a concrete type argument`() {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                import org.gradle.api.Plugin
                import org.gradle.api.Project
                class Box<T>(val project: Project)
                class ConventionPlugin : Plugin<Box<*>> {
                    override fun apply(target: Box<String>) { target.project.plugins.apply("java") }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()

        assertEquals(emptyList(), plugin.apply)
        assertEquals(listOf("apply"), plugin.notInlined)
    }
}
