package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.unified

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import kotlin.test.Test
import kotlin.test.assertEquals

class QualifiedReachabilityTest {
    @Test
    fun `a private top level namesake in another file leaves qualified apply external`() {
        assertExternal("private fun apply(id: String) {}")
    }

    @Test
    fun `a private member on a known receiver leaves qualified apply external`() {
        assertExternal("class Plugins { private fun apply(id: String) {} }", "Plugins")
    }

    @Test
    fun `a public member of a private receiver class in another file remains unreachable`() {
        assertExternal("private class Plugins { fun apply(id: String) {} }", "Plugins")
    }

    @Test
    fun `a reachable top level namesake still leaves qualified apply unread`() {
        assertExternal("fun apply(id: String) {}", unread = listOf("apply"))
    }

    @Test
    fun `a private top level namesake in the callers file still leaves qualified apply unread`() {
        assertExternal("", extra = "private fun apply(id: String) {}", unread = listOf("apply"))
    }

    private fun assertExternal(
        declaration: String,
        receiver: String = "ExternalPlugins",
        extra: String = "",
        unread: List<String> = emptyList(),
    ) {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts(
                "ConventionPlugin.kt" to """
                    $extra
                    class Project(val plugins: $receiver)
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { target.plugins.apply("java") }
                    }
                """.trimIndent(),
                "Other.kt" to declaration,
            ).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val apply = plugin.apply.single { it.name == "apply" }

        assertEquals(false, apply.inlined)
        assertEquals(listOf("java"), apply.literals())
        assertEquals(unread, plugin.notInlined)
    }
}
