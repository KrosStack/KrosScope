package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class ScopeContractRuleTest {
    @Test
    fun `a visible local extension prevents using the standard run contract`() {
        assertScope("", "fun Unrelated.run(action: () -> Unit) {}; target.run { this.setup(target) }")
    }

    @Test
    fun `an unrelated apply extension cannot establish an ordinary lambda contract`() {
        assertScope("fun Unrelated.apply(action: () -> Unit) {}", "target.apply { this.setup(target) }")
    }

    @Test
    fun `an unqualified with extension cannot establish an ordinary lambda contract`() {
        assertScope(
            "fun Unrelated.with(project: Project, action: () -> Unit) {}",
            "with(target) { this.setup(target) }",
        )
    }

    @Test
    fun `a member extension with an unrelated receiver cannot establish a run contract`() {
        assertScope(
            "",
            "target.run { this.setup(target) }",
            member = "fun Unrelated.run(action: () -> Unit) {}",
        )
    }

    @Test
    fun `a subtype receiver does not establish an equal extension receiver contract`() {
        assertScope("fun Any.run(action: () -> Unit) {}", "target.run { this.setup(target) }")
    }

    @Test
    fun `an equal extension contract does not exclude public helper namesakes`() {
        assertScope(
            "class Empty; fun Project.run(action: Empty.() -> Unit) {}",
            "target.run { setup(target) }",
            selected = false,
        )
    }

    @Test
    fun `a receiver type alias does not exclude public helper namesakes`() {
        assertScope(
            "typealias Target = Project; fun Target.run(action: () -> Unit) {}",
            "target.run { this.setup(target) }",
            selected = false,
        )
    }

    @Test
    fun `a concrete generic receiver establishes an equal extension contract`() {
        assertBindingSelection(
            """
                class Project<T>
                class Target
                fun Project<Target>.run(action: () -> Unit) {}
                class ConventionPlugin : Plugin<Project<Target>> {
                    private fun setup(project: Project<Target>) { project.plugins.apply("java") }
                    override fun apply(target: Project<Target>) { target.run { this.setup(target) } }
                }
            """.trimIndent(),
            selected = true,
        )
    }

    @Test
    fun `a generic callee receiver does not prevent unique lambda helper selection`() {
        assertBindingSelection(
            """
                class ConventionPlugin<T> : Plugin<T> {
                    fun T.run(action: () -> Unit) {}
                    private fun setup(project: T) { project.plugins.apply("java") }
                    override fun apply(target: T) { target.run { this.setup(target) } }
                }
            """.trimIndent(),
            selected = true,
        )
    }

    private fun assertScope(declaration: String, body: String, member: String = "", selected: Boolean = false) {
        assertBindingSelection(
            """
                class Unrelated
                class Project { fun setup(project: Project) { project.plugins.apply("application") } }
                $declaration
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    $member
                    override fun apply(target: Project) { $body }
                }
            """.trimIndent(),
            selected,
        )
    }
}
