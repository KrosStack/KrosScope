package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test

class CompanionAndTypeArgumentSelectionTest {
    @Test
    fun `a superclass companion competes with a top level namesake`() {
        assertBindingSelection(
            """
                open class Base {
                    companion object { fun setup(project: Project) { project.plugins.apply("application") } }
                }
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a unique superclass companion helper is followed`() {
        assertBindingSelection(
            """
                open class Base {
                    companion object { fun setup(project: Project) { project.plugins.apply("java") } }
                }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = true,
        )
    }

    @Test
    fun `a constructor callable property competes outside lambdas`() {
        assertBindingSelection(
            """
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin(val setup: (Project) -> Unit) : Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `explicit type arguments remove a local with a different type parameter count`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    fun <T> setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) {
                        fun <A, B> setup(project: Project) { project.plugins.apply("application") }
                        setup<Int>(target)
                    }
                }
            """.trimIndent(),
            selected = true,
        )
    }
}
