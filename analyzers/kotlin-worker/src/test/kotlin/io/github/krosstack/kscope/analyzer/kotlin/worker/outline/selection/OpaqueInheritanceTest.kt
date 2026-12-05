package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import kotlin.test.Test
import kotlin.test.assertEquals

class OpaqueInheritanceTest {
    @Test
    fun `an import cannot bypass opaque inherited overloads on an object`() {
        val source = """
            import conventions.Helpers.setup
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
        val helpers = """
            package conventions
            object Helpers : external.Base() {
                fun setup(project: Project) { project.plugins.apply("java") }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source, "Helpers.kt" to helpers)
                .getValue("ConventionPlugin.kt").pluginClasses.single()
        }

        assertEquals(false, plugin.apply.single { it.name == "setup" }.inlined)
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    @Test
    fun `an inherited overload can win after an argument smart cast`() {
        val source = """
            open class Project
            class SpecialProject : Project()
            class ConventionPlugin : external.Base(), Plugin<Project> {
                private fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { if (target is SpecialProject) { setup(target) } }
            }
        """.trimIndent()

        assertSource(source, false)
    }

    @Test
    fun `an inherited overload can win when a private helpers argument has a subtype`() {
        val source = """
            open class Project
            class SpecialProject : Project()
            class ConventionPlugin : external.Base(), Plugin<SpecialProject> {
                private fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: SpecialProject) { setup(target) }
            }
        """.trimIndent()

        assertSource(source, false)
    }

    @Test
    fun `an opaque base leaves a nonprivate declaration uncertain`() {
        assertHelper("fun setup(project: Project) { project.plugins.apply(\"java\") }", inlined = false)
    }

    @Test
    fun `an opaque base leaves an override uncertain`() {
        assertHelper("override fun setup(project: Project) { project.plugins.apply(\"java\") }", inlined = false)
    }

    @Test
    fun `an opaque base leaves a private helper with broader argument types uncertain`() {
        assertHelper("private fun setup(project: Any) { println(project) }", inlined = false)
    }

    @Test
    fun `an opaque base can win over a private helper using default arguments`() {
        assertHelper("private fun setup(project: Project, id: String = \"java\") {}", inlined = false)
    }

    @Test
    fun `an opaque base can win over a private vararg helper`() {
        assertHelper("private fun setup(vararg project: Project) {}", inlined = false)
    }

    @Test
    fun `a known more specific inherited overload prevents choosing a broader private helper`() {
        val source = """
            open class Base {
                fun setup(project: Project) { project.plugins.apply("application") }
            }
            class ConventionPlugin : Base(), Plugin<Project> {
                private fun setup(project: Any) { println(project) }
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()

        assertSource(source, false)
    }
}
