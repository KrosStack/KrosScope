package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class CandidateCompetitionTest {
    @Test
    fun `member and top level candidates are considered together`() {
        assertCompetition("", "fun setup(project: Project) { project.plugins.apply(\"application\") }")
    }

    @Test
    fun `member and explicitly imported candidates are considered together`() {
        assertCompetition("import other.setup")
    }

    @Test
    fun `member and star imported candidates are considered together`() {
        assertCompetition("import other.*")
    }

    @Test
    fun `an inapplicable same package function cannot hide an imported candidate`() {
        val source = """
            import other.*
            fun setup(required: String, project: Project = fallback) {}
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { setup(project = target) }
            }
        """.trimIndent()
        assertBindingSelection(source, true, "Helpers.kt" to "package other\n$HELPER")
    }

    @Test
    fun `a unique imported alias is followed inside an unknown receiver lambda`() {
        val source = """
            import other.configure as setup
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { with(external()) { setup(target) } }
            }
        """.trimIndent()
        assertBindingSelection(source, true, "Helpers.kt" to "package other\n${HELPER.replace("setup", "configure")}")
    }

    @Test
    fun `an inapplicable sole top level candidate leaves the call external`() {
        val source = """
            fun setup(required: String, project: Project = fallback) {}
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) { setup(project = target) }
            }
        """.trimIndent()
        assertExternalCall(source)
    }

    private fun assertCompetition(imports: String, topLevel: String = "") {
        val source = """
            $imports
            $topLevel
            class ConventionPlugin : Plugin<Project> {
                $HELPER
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
        assertBindingSelection(source, false, "Helpers.kt" to "package other\n$HELPER")
    }

    private companion object {
        const val HELPER = "fun setup(project: Project) { project.plugins.apply(\"java\") }"
    }
}
