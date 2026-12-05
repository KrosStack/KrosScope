package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test
import kotlin.test.assertEquals

class UnifiedSelectionTest {
    @Test
    fun `plugin application inside with is external and has no unread helper`() {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts(
                "ConventionPlugin.kt" to """
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { with(target) { apply(plugin = "x") } }
                    }
                """.trimIndent(),
            ).getValue("ConventionPlugin.kt").pluginClasses.single()
        }

        assertEquals(emptyList(), plugin.notInlined)
        assertEquals(false, plugin.apply.single { it.name == "apply" }.inlined)
    }

    @Test
    fun `a unique helper is followed in every context`() {
        listOf("setup(target)", "external { another { setup(target) } }", "extensions.configure<T> { setup(target) }")
            .forEach { call ->
                assertBindingSelection(
                    """
                        fun setup(project: Project) { project.plugins.apply("java") }
                        class ConventionPlugin : Plugin<Project> {
                            override fun apply(target: Project) { $call }
                        }
                    """.trimIndent(),
                    selected = true,
                )
            }
    }

    @Test
    fun `this it and immutable plugin aliases do not select among namesakes`() {
        listOf("this.setup(target)", "it.setup(target)", "val self = this; self.setup(target)").forEach { call ->
            assertBindingSelection(
                """
                    fun setup(project: Project) { project.plugins.apply("application") }
                    class ConventionPlugin : Plugin<Project> {
                        fun setup(project: Project) { project.plugins.apply("java") }
                        override fun apply(target: Project) { $call }
                    }
                """.trimIndent(),
                selected = false,
            )
        }
    }

    @Test
    fun `a unique local function is unread outside and inside lambdas`() {
        listOf("setup(target)", "external { setup(target) }").forEach { call ->
            assertBindingSelection(
                """
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) {
                            fun setup(project: Project) { project.plugins.apply("java") }
                            $call
                        }
                    }
                """.trimIndent(),
                selected = false,
            )
        }
    }

    @Test
    fun `an override and its overridden declaration remain two candidates`() {
        assertBindingSelection(
            """
                open class Base { open fun setup(project: Project) { project.plugins.apply("application") } }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a private namesake in another file does not count in any context`() {
        listOf("setup(target)", "external { setup(target) }").forEach { call ->
            assertBindingSelection(
                """
                    fun setup(project: Project) { project.plugins.apply("java") }
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { $call }
                    }
                """.trimIndent(),
                true,
                "Other.kt" to "package unrelated; private fun setup(project: Project) {}",
            )
        }
    }
}
