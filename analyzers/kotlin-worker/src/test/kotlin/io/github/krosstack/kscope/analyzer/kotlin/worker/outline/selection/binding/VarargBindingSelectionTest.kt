package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class VarargBindingSelectionTest {
    @Test
    fun `a positional vararg cannot supply a required following parameter`() {
        assertParameterCall("vararg markers: Int, project: Project", "setup(1, target)", false)
    }

    @Test
    fun `a named parameter following a vararg leaves the vararg optional`() {
        assertParameterCall("vararg markers: Int, project: Project", "setup(project = target)", true)
    }

    @Test
    fun `positional varargs and a named following parameter bind completely`() {
        assertParameterCall("vararg markers: Int, project: Project", "setup(1, 2, project = target)", true)
    }

    @Test
    fun `a spread argument requires a vararg parameter`() {
        assertParameterCall("project: Project", "setup(*targets)", false)
    }
}
