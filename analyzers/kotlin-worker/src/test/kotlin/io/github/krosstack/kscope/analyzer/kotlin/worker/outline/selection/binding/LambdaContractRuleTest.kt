package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class LambdaContractRuleTest {
    @Test
    fun `an unrelated source extension cannot establish an ordinary run contract`() {
        assertRun("fun Unrelated.run(action: () -> Unit) {}", selected = false)
    }

    @Test
    fun `an equal extension receiver does not exclude setup namesakes`() {
        assertRun("fun Project.run(action: () -> Unit) {}", selected = false)
    }

    @Test
    fun `standard run retains its receiver contract without a source namesake`() {
        assertRun("", selected = false)
    }

    @Test
    fun `a unique unqualified source function establishes its lambda contract`() {
        assertVisit("fun visit(action: () -> Unit) {}", selected = true)
    }

    @Test
    fun `callee overloads do not affect a unique lambda helper`() {
        assertVisit(
            "fun visit(action: () -> Unit) {}; fun visit(value: Int, action: Project.() -> Unit) {}",
            selected = true,
        )
    }

    @Test
    fun `an unqualified extension contract is unnecessary for a unique lambda helper`() {
        assertVisit("fun ConventionPlugin.visit(action: () -> Unit) {}", selected = true)
    }

    @Test
    fun `a qualified member does not establish a source lambda contract`() {
        assertRun("", selected = false, member = "fun run(action: () -> Unit) {}")
    }

    @Test
    fun `a nonbinding receiver member prevents using the standard run contract`() {
        assertRun("", selected = false, member = "fun run(value: Int, action: () -> Unit) {}")
    }

    private fun assertRun(declaration: String, selected: Boolean, member: String = "") {
        assertBindingSelection(
            """
                class Unrelated
                class Project { fun setup(project: Project) { project.plugins.apply("application") }; $member }
                $declaration
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { target.run { this.setup(target) } }
                }
            """.trimIndent(),
            selected,
        )
    }

    private fun assertVisit(declaration: String, selected: Boolean) {
        assertBindingSelection(
            """
                $declaration
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { visit { this.setup(target) } }
                }
            """.trimIndent(),
            selected,
            unread = listOf("visit"),
        )
    }
}
