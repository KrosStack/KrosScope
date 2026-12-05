package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class ArgumentBindingSelectionTest {
    @Test
    fun `a named optional argument cannot satisfy a local required parameter`() {
        assertCandidates("fun setup(required: String, project: Project = target) {}", "setup(project = target)")
    }

    @Test
    fun `a named optional argument cannot satisfy a member required parameter`() {
        assertCandidates("", "setup(project = target)", "required: String, project: Project = target")
    }

    @Test
    fun `a named optional argument cannot satisfy a top level required parameter`() {
        val source = """
            fun setup(required: String, project: Project = fallback) {}
            fun setup(project: Project) { project.plugins.apply("java") }
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { setup(project = target) }
            }
        """.trimIndent()
        assertBindingSelection(source, true)
    }

    @Test
    fun `a duplicate named argument cannot select a helper`() {
        assertParameterCall("project: Project", "setup(project = target, project = target)", false)
    }

    @Test
    fun `a positional argument cannot also bind its parameter by name`() {
        assertParameterCall("project: Project, marker: Int = 0", "setup(target, project = target)", false)
    }

    @Test
    fun `an in position named argument can precede a positional argument`() {
        assertParameterCall("marker: Int, project: Project", "setup(marker = 1, target)", true)
    }

    @Test
    fun `an out of position named argument cannot precede a positional argument`() {
        assertParameterCall("marker: Int, project: Project", "setup(project = target, 1)", false)
    }

    @Test
    fun `a named argument cannot skip a local constructor required parameter`() {
        assertCandidates("class setup(required: String, project: Project = target)", "setup(project = target)")
    }

    @Test
    fun `an inapplicable callable parameter leaves the member helper available`() {
        val source = """
            class ConventionPlugin : Plugin<Project> {
                fun setup(project: Project) { project.plugins.apply("java") }
                fun configure(project: Project, setup: (String, Project) -> Unit) { setup(project) }
                override fun apply(target: Project) { configure(target, action) }
            }
        """.trimIndent()
        assertBindingSelection(source, true)
    }

    private fun assertCandidates(local: String, call: String, member: String = "project: Project") {
        val memberPlugin = if (member == "project: Project") "java" else "application"
        val source = """
            fun setup(project: Project) { project.plugins.apply("java") }
            class ConventionPlugin : Plugin<Project> {
                fun setup($member) { project.plugins.apply("$memberPlugin") }
                override fun apply(target: Project) { $local; $call }
            }
        """.trimIndent()
        val topLevel = if (member == "project: Project") source.substringAfter('\n') else source
        assertBindingSelection(topLevel, true)
    }
}
