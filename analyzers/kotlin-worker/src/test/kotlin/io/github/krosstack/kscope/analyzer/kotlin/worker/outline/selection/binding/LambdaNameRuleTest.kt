package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class LambdaNameRuleTest {
    @Test
    fun `a unique helper is accepted inside with`() {
        assertLambdaName("with(target) { setup(target) }", selected = true)
    }

    @Test
    fun `a unique helper is accepted inside nested unknown lambdas`() {
        assertLambdaName("external { another { setup(target) } }", selected = true)
    }

    @Test
    fun `a unique helper is accepted inside dependency configuration`() {
        assertLambdaName("extensions.configure<External> { setup(target) }", selected = true)
    }

    @Test
    fun `this and it safe calls use name uniqueness`() {
        listOf("this", "this@ConventionPlugin", "it", "(it)").forEach { receiver ->
            assertLambdaName("external { $receiver?.setup(target) }", selected = true)
        }
    }

    @Test
    fun `a public declaration in another class prevents lambda inlining`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = "class Other { fun setup(project: Project) {} }",
        )
    }

    @Test
    fun `an extension in another file prevents lambda inlining`() {
        assertBindingSelection(
            """
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { with(target) { setup(target) } }
                }
            """.trimIndent(),
            selected = false,
            "Other.kt" to "package unrelated; fun String.setup(project: Project) {}",
        )
    }

    @Test
    fun `a private namesake in another class does not prevent lambda inlining`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = true,
            declarations = "class Other { private fun setup(project: Project) {} }",
        )
    }

    @Test
    fun `a callable property namesake prevents lambda inlining`() {
        assertLambdaName(
            "external { setup(target) }",
            selected = false,
            declarations = "object Other { val setup: (Project) -> Unit = {} }",
        )
    }

    @Test
    fun `a visible local namesake prevents lambda inlining when it binds`() {
        assertLambdaName("fun setup(project: Project) {}; external { setup(target) }", selected = false)
    }

    @Test
    fun `a call the unique lambda helper cannot accept is external`() {
        assertExternalCall(
            """
                class ConventionPlugin : Plugin<Project> {
                    private fun setup(project: Project) { project.plugins.apply("java") }
                    override fun apply(target: Project) { external { setup(wrong = target) } }
                }
            """.trimIndent(),
        )
    }

    @Test
    fun `an opaque plugin base preserves a unique top level helper without a declared member`() {
        assertBindingSelection(
            """
                fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : external.Base(), Plugin<Project> {
                    override fun apply(target: Project) { extensions.configure<External> { setup(target) } }
                }
            """.trimIndent(),
            selected = true,
        )
    }
}
