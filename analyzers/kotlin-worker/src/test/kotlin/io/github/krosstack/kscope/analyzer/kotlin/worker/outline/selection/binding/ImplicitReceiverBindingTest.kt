package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class ImplicitReceiverBindingTest {
    @Test
    fun `a receiver lambda cannot select the enclosing class namesake`() {
        assertReceiver("with(Helpers()) { setup(target) }", member = true)
    }

    @Test
    fun `an established foreign receiver declines its unique helper`() {
        assertReceiver("with(Helpers()) { setup(target) }")
    }

    @Test
    fun `apply retains its receiver context`() {
        assertReceiver("Helpers().apply { setup(target) }", member = true)
    }

    @Test
    fun `run retains its receiver context`() {
        assertReceiver("Helpers().run { setup(target) }", member = true)
    }

    @Test
    fun `nested receiver lambdas retain every enclosing receiver`() {
        assertReceiver("with(Helpers()) { with(Other()) { setup(target) } }", member = true)
    }

    @Test
    fun `an unknown nested receiver cannot select a known outer helper`() {
        assertReceiver("with(Helpers()) { with(external()) { setup(target) } }")
    }

    @Test
    fun `an unestablished receiver prevents selecting an enclosing helper`() {
        assertReceiver("with(external()) { setup(target) }", member = true)
    }

    @Test
    fun `a source declared receiver lambda participates in selection`() {
        assertReceiver("visit { setup(target) }", member = true)
    }

    @Test
    fun `a named extension lambda retains its receiver`() {
        assertReceiver("visit(action = { setup(target) })", member = true)
    }

    @Test
    fun `an unestablished lambda parameter contract prevents selection`() {
        assertReceiver("external { setup(target) }", member = true)
    }

    private fun assertReceiver(body: String, member: Boolean = false, selected: Boolean = false, extra: String = "") {
        val memberFunction = if (member) "fun setup(project: Project) { project.plugins.apply(\"java\") }" else ""
        val source = """
            class Helpers { fun setup(project: Project) { project.plugins.apply("java") } }
            class Other { fun setup(project: Project) { project.plugins.apply("application") } }
            fun visit(action: Helpers.() -> Unit) {}
            $extra
            class ConventionPlugin : Plugin<Project> {
                $memberFunction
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
