package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertExternalCall
import kotlin.test.Test

class ImportCandidateSelectionTest {
    @Test
    fun `aliases do not hide declarations of the written name in any context`() {
        listOf("setup(target)", "external { setup(target) }", "this.setup(target)").forEach { call ->
            assertAlias(call, "fun configure(project: Project) {}", member = HELPER, selected = false)
        }
    }

    @Test
    fun `a unique alias is followed in every context`() {
        listOf("setup(target)", "external { setup(target) }").forEach { call ->
            assertAlias(call, HELPER.replace("setup", "configure"), selected = true)
        }
    }

    @Test
    fun `unresolved explicit imports prevent following a written namesake in every context`() {
        listOf("setup(target)", "external { setup(target) }").forEach { call ->
            assertAlias(call, "", member = HELPER, selected = false)
        }
    }

    @Test
    fun `a call of a name imported from outside the sources stays an external call`() {
        listOf("setup(target)", "setup { add(target) }", "with(target) { setup(target) }").forEach { call ->
            assertExternalCall(
                """
                    import org.gradle.kotlin.dsl.setup
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { $call }
                    }
                """.trimIndent(),
            )
        }
    }

    @Test
    fun `an aliased callable constructor property competes with the written name`() {
        assertBindingSelection(
            """
                import other.Other.configure as setup
                class ConventionPlugin : Plugin<Project> {
                    $HELPER
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            false,
            "Other.kt" to "package other; class Other(val configure: (Project) -> Unit)",
        )
    }

    @Test
    fun `an alias cannot bypass an unreadable supertype of its declaring owner`() {
        assertBindingSelection(
            """
                import other.Helpers.configure as setup
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            false,
            "Other.kt" to "package other; object Helpers : external.Base() { ${HELPER.replace("setup", "configure")} }",
        )
    }

    private fun assertAlias(call: String, declaration: String, member: String = "", selected: Boolean) {
        assertBindingSelection(
            """
                import other.configure as setup
                class ConventionPlugin : Plugin<Project> {
                    $member
                    override fun apply(target: Project) { $call }
                }
            """.trimIndent(),
            selected,
            "Other.kt" to "package other; $declaration",
        )
    }

    private companion object {
        const val HELPER = "fun setup(project: Project) { project.plugins.apply(\"java\") }"
    }
}
