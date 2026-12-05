package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class LocalFunctionSelectionTest {
    @Test
    fun `a function capturing the apply target is recorded as unread`() {
        assertCaptured("fun setup() { target.plugins.apply(\"java\") }; setup()")
    }

    @Test
    fun `a function capturing an implicit project receiver is recorded as unread`() {
        assertCaptured("with(target) { fun setup() { plugins.apply(\"java\") }; setup() }")
    }

    @Test
    fun `a function capturing the target inside nested lambdas is recorded as unread`() {
        assertCaptured("fun setup() { target.plugins.apply(\"java\") }; external { another { setup() } }")
    }

    @Test
    fun `a local function competes with a top level namesake in every context`() {
        listOf("setup(target)", "external { another { setup(target) } }").forEach { call ->
            assertBindingSelection(
                """
                    fun setup(project: Project) { project.plugins.apply("java") }
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) {
                            fun setup(project: Project) { project.plugins.apply("application") }
                            $call
                        }
                    }
                """.trimIndent(),
                selected = false,
            )
        }
    }

    @Test
    fun `a function capturing a followed helpers parameter is recorded as unread`() {
        assertBindingSelection(
            """
                fun configure(project: Project) {
                    fun setup() { project.plugins.apply("java") }
                    setup()
                }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { configure(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    private fun assertCaptured(body: String) {
        val plugin = OutlineFixture().use { fixture ->
            fixture.ofSourceTexts(
                "ConventionPlugin.kt" to """
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { $body }
                    }
                """.trimIndent(),
            ).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val calls = descendants(plugin.apply)
        val setup = calls.single { it.name == "setup" }

        assertFalse(setup.inlined)
        assertEquals(emptyList(), setup.body)
        assertEquals(listOf("setup"), plugin.notInlined)
        assertEquals(emptyList(), calls.filter { it.name == "apply" })
    }

    private fun descendants(calls: List<ScriptCall>): List<ScriptCall> =
        calls.flatMap { listOf(it) + descendants(it.body) }

    @Test
    fun `a local property is not a candidate inside its own initializer`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) {
                        val setup = run { setup(target) }
                    }
                }
            """.trimIndent(),
            selected = true,
        )
    }

    @Test
    fun `a member of a local class competes with the plugin helper of the same name`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) {
                        class Helpers { fun setup(project: Project) { project.plugins.apply("application") } }
                        with(Helpers()) { this.setup(target) }
                    }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a unique member of a local class is never followed`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) {
                        class Helpers { fun setup(project: Project) { target.plugins.apply("java") } }
                        with(Helpers()) { setup(target) }
                    }
                }
            """.trimIndent(),
            selected = false,
        )
    }
}
