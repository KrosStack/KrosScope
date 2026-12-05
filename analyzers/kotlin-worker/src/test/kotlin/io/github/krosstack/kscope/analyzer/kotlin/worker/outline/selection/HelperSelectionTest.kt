package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HelperSelectionTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `a public member of a private object does not hide a file helper`() {
        val plugin = outline(
            "private fun setup(project: Project) { project.plugins.apply(\"java\") }",
            extra = """
                package acme
                private object Hidden {
                    fun setup(project: Project) { project.plugins.apply("application") }
                }
            """.trimIndent(),
        )

        assertHelper(plugin, true)
    }

    @Test
    fun `a member of the enclosing class is not followed from a nested class`() {
        val source = """
            package acme
            class Holder {
                private fun setup(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : external.Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            }
        """.trimIndent()
        val plugin = fixture.ofSourceTexts("ConventionPlugin.kt" to source)
            .getValue("ConventionPlugin.kt").pluginClasses.single()

        assertHelper(plugin, false)
    }

    @Test
    fun `an enclosing private helper competes with an inherited helper`() {
        val source = """
            package acme
            open class Base { fun setup(project: Project) { project.plugins.apply("java") } }
            class Holder {
                private fun setup(project: Project) { project.plugins.apply("application") }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            }
        """.trimIndent()
        val plugin = fixture.ofSourceTexts("ConventionPlugin.kt" to source)
            .getValue("ConventionPlugin.kt").pluginClasses.single()

        assertHelper(plugin, false)
    }

    @Test
    fun `this and an immutable alias select the plugin member`() {
        val plugins = listOf("this.setup(target)", "val self = this; self.setup(target)")
            .map { outline(member = HELPER, call = it) }
        plugins.forEach { assertHelper(it, true) }

        assertEquals(listOf(emptyList(), emptyList()), plugins.map { it.notInlined })
    }

    @Test
    fun `an arbitrary qualified helper call has an explicit unread outcome`() {
        val plugin = outline(member = HELPER, call = "other.setup(target)")

        assertHelper(plugin, false)
    }

    @Test
    fun `an unresolved alias never falls back to its written name`() {
        val plugin = outline(
            imports = "import external.configure as setup",
            extra = "package unrelated\n$HELPER",
        )

        assertHelper(plugin, false)
    }

    @Test
    fun `an unavailable base preserves a top level helper without a declared member namesake`() {
        val source = """
            package acme
            $HELPER
            class ConventionPlugin : external.Base(), Plugin<Project> {
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
        val plugin = fixture.ofSourceTexts("ConventionPlugin.kt" to source)
            .getValue("ConventionPlugin.kt").pluginClasses.single()

        assertHelper(plugin, true)
    }

    @Test
    fun `an explicit alias competes with a top level file namesake`() {
        val plugins = listOf("conventions.configure", "external.configure").map { imported ->
            outline(
                topLevel = HELPER.replace("java", "application"),
                imports = "import $imported as setup",
                extra = "package conventions\n${HELPER.replace("setup", "configure")}",
            )
        }
        assertHelper(plugins.first(), false)
        assertHelper(plugins.last(), false)

        assertEquals(listOf(listOf("setup"), listOf("setup")), plugins.map { it.notInlined })
    }

    private fun outline(
        topLevel: String = "",
        member: String = "",
        call: String = "setup(target)",
        imports: String = "",
        extra: String = "",
    ): PluginClassOutline = fixture.ofSourceTexts(
        "Hidden.kt" to extra,
        "ConventionPlugin.kt" to """
            package acme
            $imports
            $topLevel
            class ConventionPlugin : Plugin<Project> {
                $member
                override fun apply(target: Project) { $call }
            }
        """.trimIndent(),
    ).getValue("ConventionPlugin.kt").pluginClasses.single()

    private fun assertHelper(plugin: PluginClassOutline, inlined: Boolean) {
        val call = plugin.apply.single { it.name == "setup" }

        assertEquals(inlined, call.inlined)
        assertEquals(if (inlined) listOf("val", "apply") else emptyList(), call.body.map { it.name })
        assertEquals(
            if (inlined) listOf("java") else emptyList(),
            call.body.filter { it.name == "apply" }
                .flatMap { it.literals() },
        )
        assertEquals(if (inlined) emptyList() else listOf("setup"), plugin.notInlined)
    }

    private companion object {
        const val HELPER = "fun setup(project: Project) { project.plugins.apply(\"java\") }"
    }
}
