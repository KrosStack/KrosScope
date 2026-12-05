package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import kotlin.test.Test
import kotlin.test.assertEquals

class BoundArgumentOutlineTest {
    @Test
    fun `a positional argument following an in position name retains its parameter`() {
        assertBindings("marker: Int, project: Project", "setup(marker = 1, target)", listOf("1"))
    }

    @Test
    fun `vararg bindings retain every supplied value and the following named parameter`() {
        assertBindings("vararg marker: Int, project: Project", "setup(1, 2, project = target)", listOf("1", "2"))
    }

    @Test
    fun `an empty vararg does not consume a following named parameter`() {
        assertBindings("vararg marker: Int, project: Project", "setup(project = target)", emptyList())
    }

    private fun assertBindings(parameters: String, call: String, markers: List<String>) {
        val source = """
            class ConventionPlugin : Plugin<Project> {
                fun setup($parameters) { project.plugins.apply("java") }
                override fun apply(target: Project) { $call }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val setup = plugin.apply.single { it.name == "setup" }
        val bindings = setup.body.filter { it.name == "val" }.associateBy { it.literals().first() }

        assertEquals(true, setup.inlined)
        assertEquals(markers, bindings.getValue("marker").arguments.drop(1).map { it.expression })
        assertEquals(listOf("target"), bindings.getValue("project").arguments.drop(1).map { it.expression })
        assertEquals(listOf("java"), setup.body.single { it.name == "apply" }.literals())
        assertEquals(emptyList(), plugin.notInlined)
    }
}
