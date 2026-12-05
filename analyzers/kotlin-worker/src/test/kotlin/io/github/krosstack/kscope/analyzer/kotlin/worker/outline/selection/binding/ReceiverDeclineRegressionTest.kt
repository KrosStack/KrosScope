package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class ReceiverDeclineRegressionTest {
    @Test
    fun `a constructed base receiver cannot dispatch to the plugin override`() {
        assertBindingSelection(
            """
                open class Base {
                    open fun setup(project: Project) { project.plugins.apply("application") }
                    fun configure(project: Project) { with(Base()) { setup(project) } }
                }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { configure(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a labelled outer receiver cannot select the plugin namesake`() {
        assertBindingSelection(
            """
                class Outer {
                    fun setup(project: Project) { project.plugins.apply("application") }
                    inner class ConventionPlugin : Plugin<Project> {
                        fun setup(project: Project) { project.plugins.apply("java") }
                        override fun apply(target: Project) { with(this@Outer) { setup(target) } }
                    }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a source with ordinary lambda cannot capture the outer plugin alias named it`() {
        assertBindingSelection(
            """
                class Foreign { fun setup(project: Project) { project.plugins.apply("application") } }
                fun with(value: Foreign, block: (Foreign) -> Unit) {}
                class ConventionPlugin : Plugin<Project> {
                    fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) {
                        val it = this
                        with(Foreign()) { it.setup(target) }
                    }
                }
            """.trimIndent(),
            selected = false,
            unread = listOf("with"),
        )
    }
}
