package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test

class ConstructorReachabilityTest {
    @Test
    fun `private primary and secondary constructors in another file leave a unique helper`() {
        privateConstructors.forEach { declaration ->
            assertBindingSelection(plugin(), true, "Other.kt" to declaration)
        }
    }

    @Test
    fun `private constructors remain inaccessible from elsewhere in their own file`() {
        privateConstructors.forEach { declaration ->
            assertBindingSelection("$declaration\n${plugin()}", selected = true)
        }
    }

    @Test
    fun `private primary and secondary constructors compete inside their own class`() {
        listOf("private constructor(project: Project)", "").forEach { primary ->
            val secondary = if (primary.isEmpty()) "private constructor(project: Project)" else ""
            assertBindingSelection(
                """
                    fun setup(project: Project) { project.plugins.apply("java") }
                    class setup $primary : Plugin<Project> {
                        $secondary
                        override fun apply(target: Project) { setup(target) }
                    }
                """.trimIndent(),
                selected = false,
            )
        }
    }

    @Test
    fun `an inaccessible secondary constructor cannot hide an applicable public primary constructor`() {
        assertBindingSelection(
            plugin(),
            false,
            "Other.kt" to "class setup(project: Project) { private constructor() : this(Project()) }",
        )
    }

    @Test
    fun `private constructors with an inapplicable public overload leave the helper unique`() {
        assertBindingSelection(
            plugin(),
            true,
            "Other.kt" to "class setup() { private constructor(project: Project) : this() }",
        )
    }

    @Test
    fun `private containing classes restrict public constructors to their file`() {
        val declaration = "private class setup(project: Project)"
        assertBindingSelection(plugin(), true, "Other.kt" to declaration)
        assertBindingSelection("$declaration\n${plugin()}", selected = false)
    }

    @Test
    fun `protected and internal constructors remain candidates`() {
        listOf("protected", "internal").forEach { visibility ->
            assertBindingSelection(plugin(), false, "Other.kt" to "class setup $visibility constructor(p: Project)")
        }
    }

    private fun plugin(): String = """
        fun setup(project: Project) { project.plugins.apply("java") }
        class ConventionPlugin : Plugin<Project> {
            override fun apply(target: Project) { setup(target) }
        }
    """.trimIndent()

    private companion object {
        val privateConstructors = listOf(
            "class setup private constructor(project: Project)",
            "class setup { private constructor(project: Project) }",
        )
    }
}
