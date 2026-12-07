package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PluginEntryPointTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `the Plugin override wins over an earlier String overload`() {
        val plugin = outline("fun apply(id: String) { println(id) }")

        assertEntry(plugin, listOf("apply"))
    }

    @Test
    fun `aliases settings and a vararg overload preserve the Plugin override`() {
        val plugins = listOf(
            "import org.gradle.api.Project as Target" to "Target",
            "typealias Target = org.gradle.api.Project" to "Target",
            "" to "org.gradle.api.Project",
            "" to "org.gradle.api.initialization.Settings",
        ).map { (declaration, type) -> outline("fun apply(vararg ids: String) {}", declaration, type) }
        plugins.forEach { assertEntry(it, listOf("apply")) }

        assertEquals(List(plugins.size) { listOf("apply") }, plugins.map { it.notInlined })
    }

    @Test
    fun `single apply declarations remain readable without an override modifier`() {
        val plugins = listOf("", "override ").flatMap { modifier ->
            listOf("Project", "org.gradle.api.Project", "Target").map { type ->
                outline("", "import org.gradle.api.Project as Target", type, modifier)
            }
        }
        plugins.forEach(::assertEntry)

        assertEquals(List(plugins.size) { emptyList() }, plugins.map { it.notInlined })
    }

    @Test
    fun `unproven entry points are reported instead of selecting the first overload`() {
        val plugin = outline("fun apply(id: String) {}", modifier = "")

        assertEquals(emptyList(), plugin.apply)
        assertEquals(emptyList(), plugin.apply.flatMap { it.literals() })
        assertEquals(emptyList(), plugin.apply.filter { it.inlined })
        assertEquals(listOf("apply"), plugin.notInlined)
    }

    @Test
    fun `the Plugin contract and parameter can spell the same aliased type differently`() {
        val plugins = listOf(
            "import org.gradle.api.Project as GradleProject",
            "typealias GradleProject = org.gradle.api.Project",
        ).map { declaration ->
            outline("fun apply(id: String) {}", declaration, "GradleProject", pluginType = "org.gradle.api.Project")
        }
        plugins.forEach { assertEntry(it, listOf("apply")) }

        assertEquals(List(plugins.size) { listOf("apply") }, plugins.map { it.notInlined })
    }

    private fun outline(
        overload: String,
        declaration: String = "",
        type: String = "Project",
        modifier: String = "override ",
        pluginType: String = type,
    ): PluginClassOutline = fixture.ofSourceTexts(
        "ConventionPlugin.kt" to """
            package acme
            $declaration
            class ConventionPlugin : Plugin<$pluginType> {
                $overload
                ${modifier}fun apply(target: $type) { setup(target) }
                fun setup(project: $type) { project.plugins.apply("java") }
            }
        """.trimIndent(),
    ).getValue("ConventionPlugin.kt").pluginClasses.single()

    private fun assertEntry(plugin: PluginClassOutline, unread: List<String> = emptyList()) {
        val helper = plugin.apply.single { it.name == "setup" }

        assertEquals(listOf("val", "setup"), plugin.apply.map { it.name })
        assertEquals(true, helper.inlined)
        assertEquals(listOf("val", "apply"), helper.body.map { it.name })
        assertEquals(listOf("java"), helper.body.last().literals())
        assertEquals(unread, plugin.notInlined)
    }
}
