package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test

class CandidateRemovalTest {
    @Test
    fun `an unknown named argument removes a namesake in every context`() {
        assertRemoval("fun setup(other: Project) {}", "setup(project = target)")
    }

    @Test
    fun `too many positional arguments remove a namesake in every context`() {
        assertRemoval("fun setup() {}", "setup(target)")
    }

    @Test
    fun `a missing required parameter removes a namesake in every context`() {
        assertRemoval("fun setup(project: Project, required: String) {}", "setup(target)")
    }

    @Test
    fun `explicit type argument count removes a namesake in every context`() {
        assertRemoval("fun <A, B> setup(project: Project) {}", "setup<Int>(target)", generic = "<T>")
    }

    @Test
    fun `a visibly noncallable declared property type removes a namesake in every context`() {
        assertRemoval("val setup: Int = 0", "setup(target)")
    }

    @Test
    fun `a callable property with incompatible arity is removed in every context`() {
        assertRemoval("val setup: () -> Unit = {}", "setup(target)")
    }

    @Test
    fun `argument types cannot remove a namesake in every context`() {
        assertRemoval("fun setup(project: String) {}", "setup(target)", selected = false)
    }

    private fun assertRemoval(decoy: String, call: String, generic: String = "", selected: Boolean = true) {
        listOf(call, "external { another { $call } }", "extensions.configure<External> { $call }").forEach { body ->
            assertBindingSelection(
                """
                    class ConventionPlugin : Plugin<Project> {
                        fun $generic setup(project: Project) { project.plugins.apply("java") }
                        override fun apply(target: Project) { $body }
                    }
                """.trimIndent(),
                selected,
                "Other.kt" to "package unrelated; $decoy",
            )
        }
    }
}
