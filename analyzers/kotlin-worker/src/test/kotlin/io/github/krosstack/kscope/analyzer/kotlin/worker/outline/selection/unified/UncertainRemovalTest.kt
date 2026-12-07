package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test

class UncertainRemovalTest {
    @Test
    fun `classes that a call cannot instantiate leave a unique helper`() {
        listOf("enum class setup { VALUE }", "abstract class setup", "sealed class setup", "interface setup").forEach {
            assertBindingSelection(
                """
                    class ConventionPlugin : Plugin<Project> {
                        fun Project.setup() { plugins.apply("java") }
                        override fun apply(target: Project) { with(target) { setup() } }
                    }
                """.trimIndent(),
                selected = true,
                "Other.kt" to "package other; $it",
            )
        }
    }

    @Test
    fun `a generic override keeps the defaults of the declaration it may override`() {
        assertBindingSelection(
            """
                open class Base {
                    open fun <T> setup(project: Project, marker: Int = 0) { project.plugins.apply("application") }
                }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun <T> setup(project: Project, marker: Int) { project.plugins.apply("java") }
                    override fun apply(target: Project) { this.setup<String>(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `an override keeps inherited defaults when parameter types are not resolved`() {
        val base = "open fun setup(project: Project, marker: Int = 0) {}"

        assertBindingSelection(
            """
                import org.gradle.api.*
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun setup(project: Project, marker: Int) { project.plugins.apply("java") }
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = false,
            "Base.kt" to "import org.gradle.api.*; open class Base { $base }",
        )
    }

    @Test
    fun `an overriding member extension keeps the inherited default`() {
        assertBindingSelection(
            """
                interface Base { fun Project.setup(marker: Int = 0) { plugins.apply("application") } }
                class ConventionPlugin : Base, Plugin<Project> {
                    override fun Project.setup(marker: Int) { plugins.apply("java") }
                    override fun apply(target: Project) { with(target) { setup() } }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `a parenthesized alias of a function type removes a property that cannot bind`() {
        assertBindingSelection(
            """
                typealias Action = (Project, String) -> Unit
                class ConventionPlugin(val setup: (Action)) : Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
            selected = true,
            "Helpers.kt" to "fun setup(project: Project) { project.plugins.apply(\"java\") }",
        )
    }

    @Test
    fun `an overriding invoke without the operator modifier keeps a property callable`() {
        assertBindingSelection(
            """
                open class Base { open operator fun invoke(base: Project) {} }
                class Action : Base() { override fun invoke(project: Project) {} }
                class ConventionPlugin(val setup: Action) : Plugin<Project> {
                    override fun apply(target: Project) { setup(project = target) }
                }
            """.trimIndent(),
            selected = false,
            "Helpers.kt" to "fun setup(project: Project) { project.plugins.apply(\"java\") }",
        )
    }
}
