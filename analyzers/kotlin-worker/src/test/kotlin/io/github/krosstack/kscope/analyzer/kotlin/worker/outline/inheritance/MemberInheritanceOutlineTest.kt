package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.inheritance

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MemberInheritanceOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `overloads with identical type spellings in different files remain ambiguous`() {
        val plugin = fixture.ofSourceTexts(
            "One.kt" to "package one\nclass Config",
            "Two.kt" to "package two\nclass Config",
            "Base.kt" to """
                package acme
                import one.Config
                import org.gradle.api.Project
                open class Base {
                    fun setup(project: Project, config: Config) { project.plugins.apply("java") }
                }
            """.trimIndent(),
            "ConventionPlugin.kt" to """
                package acme
                import two.Config
                import org.gradle.api.Plugin
                import org.gradle.api.Project
                class ConventionPlugin : Base(), Plugin<Project> {
                    fun setup(project: Project, config: Config) { project.plugins.apply("application") }
                    override fun apply(target: Project) { setup(target, one.Config()) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()

        assertUnknown(
            plugin,
            listOf(ScriptArgument(null, null, "target", ScriptExpression.Access("target")), configArgument()),
        )
    }

    @Test
    fun `member overloads with different parameter counts resolve by argument count`() {
        val plugin = pluginOf(
            """
                open class Base {
                    fun setup(project: Project) { project.plugins.apply("base") }
                }
            """.trimIndent(),
            "fun setup(project: Project, id: String) { project.pluginManager.apply(id) }",
            "setup(target, \"java\")",
        )

        assertResolved(
            plugin,
            listOf(
                ScriptArgument(null, null, "target", ScriptExpression.Access("target")),
                ScriptArgument(null, "java", "\"java\""),
            ),
        )
    }

    @Test
    fun `member overloads with different parameter names resolve by named arguments`() {
        val plugin = pluginOf(
            """
                open class Base {
                    fun setup(project: Project, number: Int) { project.plugins.apply("base") }
                }
            """.trimIndent(),
            "fun setup(project: Project, id: String) { project.pluginManager.apply(id) }",
            "setup(target, id = \"java\")",
        )

        assertResolved(
            plugin,
            listOf(
                ScriptArgument(null, null, "target", ScriptExpression.Access("target")),
                ScriptArgument("id", "java", "\"java\""),
            ),
        )
    }

    private fun configArgument(): ScriptArgument = ScriptArgument(
        null,
        null,
        "one.Config()",
        ScriptExpression.Call(
            ScriptCall("Config", null, emptyList(), emptyList(), emptyMap(), TextRange(7, 61, 7, 69)),
            ScriptExpression.Access("one"),
        ),
    )

    private fun pluginOf(base: String, member: String, call: String): PluginClassOutline = fixture.ofSourceTexts(
        "Base.kt" to "package acme\nimport org.gradle.api.Project\n$base",
        "ConventionPlugin.kt" to """
                package acme
                import org.gradle.api.Plugin
                import org.gradle.api.Project
                class ConventionPlugin : Base(), Plugin<Project> {
                    $member
                    override fun apply(target: Project) { $call }
                }
        """.trimIndent(),
    ).getValue("ConventionPlugin.kt").pluginClasses.single()

    private fun assertResolved(plugin: PluginClassOutline, arguments: List<ScriptArgument>) {
        val range = plugin.apply.single { it.name == "setup" }.range
        val application = ScriptCall(
            name = "apply",
            receiver = "project.pluginManager",
            arguments = listOf(ScriptArgument(null, null, "id", ScriptExpression.Access("id"))),
            body = emptyList(),
            assignments = emptyMap(),
            range = range,
        )
        val setup = ScriptCall(
            name = "setup",
            receiver = null,
            arguments = arguments,
            body = listOf(
                binding(
                    "project",
                    "Project",
                    ScriptArgument(null, null, "target", ScriptExpression.Access("target")),
                    range,
                ),
                binding("id", "String", ScriptArgument(null, "java", "\"java\""), range),
                application,
            ),
            assignments = emptyMap(),
            range = range,
            inlined = true,
        )
        val target = binding("target", "Project", null, plugin.range)

        assertEquals(listOf(target, setup), plugin.apply)
        assertEquals(emptyList(), plugin.notInlined)
    }

    private fun assertUnknown(plugin: PluginClassOutline, arguments: List<ScriptArgument>) {
        val range = plugin.apply.single { it.name == "setup" }.range
        val setup = ScriptCall("setup", null, arguments, emptyList(), emptyMap(), range)
        val target = binding("target", "Project", null, plugin.range)

        assertEquals(listOf(target, setup), plugin.apply)
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    private fun binding(name: String, type: String, value: ScriptArgument?, range: TextRange): ScriptCall = ScriptCall(
        name = "val",
        receiver = null,
        arguments = listOf(ScriptArgument(null, name, name)) + listOfNotNull(value),
        body = emptyList(),
        assignments = emptyMap(),
        range = range,
        typeArguments = listOf(type),
    )
}
