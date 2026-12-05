package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertBindingSelection
import kotlin.test.Test
import kotlin.test.assertEquals

class NullableTargetIdentityTest {
    @Test
    fun `a nullable target alias preserves the plugin entry body`() {
        assertEntry("org.gradle.api.Project?", "Target", "Target")
    }

    @Test
    fun `nullable aliases and their inner types have the same entry identity`() {
        assertEntry("org.gradle.api.Project?", "Target", "org.gradle.api.Project")
        assertEntry("org.gradle.api.Project?", "org.gradle.api.Project", "Target")
    }

    @Test
    fun `parenthesized nullable aliases expand through the same identity rule`() {
        assertEntry("((org.gradle.api.Project)?)?", "Target", "(org.gradle.api.Project?)")
        assertEntry("(org.gradle.api.Project?)", "(Target)?", "Target")
    }

    @Test
    fun `nullable alias chains expand on both sides of the entry signature`() {
        assertEntry("Other", "Target", "org.gradle.api.Project?", "typealias Other = org.gradle.api.Project?")
    }

    @Test
    fun `nullable aliases preserve inherited defaults when matching overrides`() {
        assertBindingSelection(
            """
                typealias Target = org.gradle.api.Project?
                open class Base {
                    open fun setup(project: Target, marker: Int = 0) { project.plugins.apply("java") }
                }
                class ConventionPlugin : Base(), Plugin<Target> {
                    override fun setup(project: Target, marker: Int) { project.plugins.apply("java") }
                    override fun apply(target: Target) { setup(target) }
                }
            """.trimIndent(),
            selected = false,
        )
    }

    @Test
    fun `equal specializations of a generic alias have the same entry identity`() {
        val box = "class Box<T>; typealias Boxed<T> = Box<T>"

        assertEntry("org.gradle.api.Project", "Boxed<String>", "Boxed<String>", box)
        assertEntry("org.gradle.api.Project", "Boxed<Target?>", "Boxed<org.gradle.api.Project>", box)
    }

    private fun assertEntry(alias: String, target: String, parameter: String, extra: String = "") {
        val source = """
            $extra
            typealias Target = $alias
            class ConventionPlugin : Plugin<$target> {
                override fun apply(project: $parameter) { project.plugins.apply("java") }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }

        assertEquals(listOf("val", "apply"), plugin.apply.map { it.name })
        assertEquals(listOf("java"), plugin.apply.last().literals())
        assertEquals(emptyList(), plugin.notInlined)
    }
}
