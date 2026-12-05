package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import kotlin.test.Test

class OpaqueSupertypeRuleTest {
    @Test
    fun `a when type pattern cannot establish a private helper above an opaque base`() {
        assertSource(
            """
                open class Project
                class SpecialProject : Project()
                class ConventionPlugin : external.Base(), Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) {
                        when (target) { is SpecialProject -> Unit; else -> return }
                        this.setup(target)
                    }
                }
            """.trimIndent(),
            inlined = false,
        )
    }

    @Test
    fun `an opaque interface prevents selecting a private member`() {
        assertSource(
            """
                class ConventionPlugin : external.Contract, Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            inlined = false,
        )
    }

    @Test
    fun `an opaque ancestor prevents selecting a private member of a source subclass`() {
        assertSource(
            """
                open class Base : external.Base()
                class ConventionPlugin : Base(), Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            inlined = false,
        )
    }

    @Test
    fun `a source base permits selecting a unique private helper`() {
        assertSource(
            """
                open class Base
                class ConventionPlugin : Base(), Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { this.setup(target) }
                }
            """.trimIndent(),
            inlined = true,
        )
    }

    @Test
    fun `an opaque base preserves an unambiguous top level helper without a declared member`() {
        assertSource(
            """
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : external.Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            inlined = true,
        )
    }

    @Test
    fun `a nonbinding member above an opaque base prevents selecting a top level namesake`() {
        assertSource(
            """
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : external.Base(), Plugin<Project> {
                    private fun setup(project: Project, required: String) {}
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            inlined = false,
        )
    }

    @Test
    fun `a callable property above an opaque base prevents selecting a top level namesake`() {
        assertSource(
            """
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : external.Base(), Plugin<Project> {
                    private val setup: (Project) -> Unit = {}
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            inlined = false,
        )
    }

    @Test
    fun `a constructor callable above an opaque base prevents selecting a top level namesake`() {
        assertSource(
            """
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin(private val setup: (Project) -> Unit) : external.Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            inlined = false,
        )
    }
}
