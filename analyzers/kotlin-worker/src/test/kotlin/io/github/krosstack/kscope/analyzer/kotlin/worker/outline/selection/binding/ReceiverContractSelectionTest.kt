package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class ReceiverContractSelectionTest {
    @Test
    fun `a member of another class is not followed through a lambda receiver contract`() {
        assertContract("fun visit(action: Helpers.() -> Unit) {}", "visit { setup(target) }", selected = false)
    }

    @Test
    fun `a readable ordinary lambda does not invent an implicit receiver`() {
        assertContract("fun visit(action: () -> Unit) {}", "visit { setup(target) }", member = true)
    }

    @Test
    fun `nested lambdas do not establish the receiver of a member of another class`() {
        assertContract("", "with(Helpers()) { with(Other()) { setup(target) } }", selected = false)
    }

    @Test
    fun `nested this lambdas do not establish the receiver of a member of another class`() {
        assertContract("", "with(Helpers()) { with(this) { setup(target) } }", selected = false)
    }

    @Test
    fun `an extension helper retains its receiver when its body is inlined`() {
        val source = """
            class Helpers { fun setup(project: Project) { project.plugins.apply("java") } }
            fun Helpers.configure(project: Project) { setup(project) }
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { with(Helpers()) { configure(target) } }
            }
        """.trimIndent()
        assertBindingSelection(source, true)
    }

    @Test
    fun `a local scope function does not exclude public helper namesakes`() {
        val source = """
            class Helpers { fun setup(project: Project) { project.plugins.apply("application") } }
            class ConventionPlugin : Plugin<Project> {
                fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) {
                    fun with(helper: Helpers, action: () -> Unit) {}
                    with(Helpers()) { setup(target) }
                }
            }
        """.trimIndent()
        assertBindingSelection(source, false, unread = listOf("with"))
    }

    @Test
    fun `extensions of a receiver superclass still compete with lexical members`() {
        val source = """
            open class Helpers
            class Child : Helpers()
            fun Helpers.setup(project: Project) { project.plugins.apply("application") }
            class ConventionPlugin : Plugin<Project> {
                fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { with(Child()) { setup(target) } }
            }
        """.trimIndent()
        assertBindingSelection(source, false)
    }

    @Test
    fun `a generic extension receiver cannot be discarded in favor of a lexical member`() {
        assertReceiverCompetition("fun <T> T.setup(project: Project) {}", "setup(target)")
    }

    @Test
    fun `a nullable receiver extension still competes for a nonnullable receiver`() {
        assertReceiverCompetition(
            "class Helpers; fun Helpers?.setup(project: Project) {}",
            "with(Helpers()) { setup(target) }",
        )
    }

    private fun assertReceiverCompetition(extra: String, body: String) {
        val source = """
            $extra
            class ConventionPlugin : Plugin<Project> {
                fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { $body }
            }
        """.trimIndent()
        assertBindingSelection(source, false)
    }

    private fun assertContract(extra: String, body: String, member: Boolean = false, selected: Boolean = member) {
        val helper = "fun setup(project: Project) { project.plugins.apply(\"java\") }"
        val source = """
            class Helpers { ${if (member) "" else helper} }
            class Other
            $extra
            class ConventionPlugin : Plugin<Project> {
                ${if (member) helper else ""}
                override fun apply(target: Project) { $body }
            }
        """.trimIndent()
        assertBindingSelection(
            source,
            selected,
            unread = if (body.startsWith("visit")) listOf("visit") else emptyList(),
        )
    }
}
