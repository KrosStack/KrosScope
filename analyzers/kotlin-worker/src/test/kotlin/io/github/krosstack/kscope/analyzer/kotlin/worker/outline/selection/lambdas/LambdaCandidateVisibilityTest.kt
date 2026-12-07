package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.lambdas

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertLambdaName
import kotlin.test.Test
import kotlin.test.assertEquals

class LambdaCandidateVisibilityTest {
    @Test
    fun `a private namesake in another file is excluded`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { with(target) { setup(target) } }
                }
            """.trimIndent(),
            selected = true,
            "Other.kt" to "private fun setup(project: Project) {}",
        )
    }

    @Test
    fun `a private file namesake participates when its arguments bind`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = "private fun setup(project: Project) {}",
        )
    }

    @Test
    fun `an enclosing private member namesake participates`() {
        assertBindingSelection(
            """
                class Outer {
                    private fun setup(project: Project) {}
                    class ConventionPlugin : Plugin<Project> {
                        private fun setup(project: Project) { project.plugins.apply("java") }
                        override fun apply(target: Project) { with(target) { setup(target) } }
                    }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a public member of a private owner in another file is excluded`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { with(target) { setup(target) } }
                }
            """.trimIndent(),
            selected = true,
            "Other.kt" to "private object Other { fun setup(project: Project) {} }",
        )
    }

    @Test
    fun `a namesake in an unrelated local scope is excluded`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = true,
            declarations = "fun other() { fun setup(project: Project) {} }",
        )
    }

    @Test
    fun `an inaccessible protected namesake still counts as a nonprivate declaration`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = "open class Other { protected fun setup(project: Project) {} }",
        )
    }

    @Test
    fun `a declared scalar property namesake is excluded`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = true,
            declarations = "object Other { val setup: Int = 1 }",
        )
    }

    @Test
    fun `a unique local helper is a candidate that is not followed`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) {
                        fun setup(project: Project) { project.plugins.apply("java") }
                        external { setup(target) }
                    }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `an opaque plugin base still prevents selecting its unique member in a lambda`() {
        assertLambdaName("external { this.setup(target) }", selected = false, ancestry = "external.Base(), ")
    }

    @Test
    fun `a qualified expression retains the existing qualified call rule`() {
        assertLambdaName("external { Foreign().setup(target) }", selected = false, declarations = "class Foreign")
    }

    @Test
    fun `no accessible declaration leaves a lambda call external`() {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts(
                "ConventionPlugin.kt" to """
                    class Other { private fun setup() {} }
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { with(target) { setup(target) } }
                    }
                """.trimIndent(),
            ).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        assertEquals(emptyList(), plugin.notInlined)
        assertEquals(false, plugin.apply.single { it.name == "setup" }.inlined)
    }
}
