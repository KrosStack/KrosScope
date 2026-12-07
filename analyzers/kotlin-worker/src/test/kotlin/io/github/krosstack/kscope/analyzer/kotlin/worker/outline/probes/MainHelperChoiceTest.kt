package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.probes

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import kotlin.test.Test
import kotlin.test.assertEquals

class MainHelperChoiceTest {
    @Test
    fun `a declaration in a later lambda retains the earlier helper outline as on main`() {
        val source = """
            package acme
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            class ConventionPlugin : Plugin<Project> {
                private fun setup(project: Project) { project.pluginManager.apply("java") }
                override fun apply(target: Project) {
                    setup(target)
                    run {
                        fun setup(project: Project) { project.pluginManager.apply("application") }
                    }
                }
            }
        """.trimIndent()
        val range = TextRange(4, 1, 12, 2)
        val setup = setup(TextRange(7, 9, 7, 22))
        val run = ScriptCall(
            "run",
            null,
            emptyList(),
            emptyList(),
            emptyMap(),
            TextRange(8, 9, 10, 10),
            hasLambda = true,
        )
        val expected = PluginClassOutline(
            "acme.ConventionPlugin",
            listOf(binding("target", null, range), setup, run),
            range,
        )

        assertEquals(expected, outline(source))
    }

    @Test
    fun `a plugin manager call beside an unrelated apply retains its outline as on main`() {
        val source = """
            package acme
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            class NotAPlugin {
                fun apply(project: Project) { project.pluginManager.apply("application") }
            }
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) {
                    target.pluginManager.apply("java")
                }
            }
        """.trimIndent()
        val range = TextRange(7, 1, 11, 2)
        val call = application("target.pluginManager", TextRange(9, 9, 9, 43))
        val expected = PluginClassOutline(
            "acme.ConventionPlugin",
            listOf(binding("target", null, range), call),
            range,
        )

        assertEquals(expected, outline(source))
    }

    private fun outline(source: String): PluginClassOutline = OutlineFixture().use {
        it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
    }

    private fun setup(range: TextRange): ScriptCall = ScriptCall(
        name = "setup",
        receiver = null,
        arguments = listOf(ScriptArgument(null, null, "target", ScriptExpression.Access("target"))),
        body = listOf(
            binding("project", ScriptArgument(null, null, "target", ScriptExpression.Access("target")), range),
            application("project.pluginManager", range),
        ),
        assignments = emptyMap(),
        range = range,
        inlined = true,
    )

    private fun application(receiver: String, range: TextRange): ScriptCall = ScriptCall(
        name = "apply",
        receiver = receiver,
        arguments = listOf(ScriptArgument(null, "java", "\"java\"")),
        body = emptyList(),
        assignments = emptyMap(),
        range = range,
    )

    private fun binding(name: String, value: ScriptArgument?, range: TextRange): ScriptCall = ScriptCall(
        name = "val",
        receiver = null,
        arguments = listOf(ScriptArgument(null, name, name)) + listOfNotNull(value),
        body = emptyList(),
        assignments = emptyMap(),
        range = range,
        typeArguments = listOf("Project"),
    )
}
