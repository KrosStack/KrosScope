package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FunctionInlinerContractTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    private fun pluginOf(declarations: String, applyBody: String): PluginClassOutline {
        val source = """
            package acme

            $declarations

            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) {
                    $applyBody
                }
            }
        """.trimIndent()
        return fixture.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt")
            .pluginClasses.single()
    }

    @Test
    fun `inlined calls and assigned values are placed at the invocation`() {
        val plugin = pluginOf(
            """
            fun Project.setup() {
                extensions.configure<LibraryExtension> {
                    compileSdkVersion(34)
                    compileSdk = 35
                }
            }
            """.trimIndent(),
            "with(target) { setup() }",
        )
        val helper = plugin.apply.single { it.name == "setup" }
        val configuration = helper.body.single { it.name == "configure" }

        assertEquals(helper.range, configuration.range)
        assertEquals(helper.range, configuration.body.single().range)
        assertEquals(helper.range, configuration.assignedValues.getValue("compileSdk").range)
    }

    @Test
    fun `a unique public method of another class is a candidate that is not followed`() {
        val plugin = pluginOf(
            "class Elsewhere { fun configure(project: Project) { project.plugins.apply(\"java\") } }",
            "configure(target)",
        )

        val call = plugin.apply.single { it.name == "configure" }

        assertEquals(false, call.inlined)
        assertEquals(emptyList(), call.body)
        assertEquals(listOf("configure"), plugin.notInlined)
    }

    @Test
    fun `a helper given an empty lambda is not the overload without one`() {
        val plugin = pluginOf(
            """
            fun Project.setup() { plugins.apply("java") }
            fun Project.setup(action: () -> Unit) { action() }
            """.trimIndent(),
            "with(target) { setup {} }",
        )

        val call = plugin.apply.single { it.name == "setup" }

        assertTrue(call.body.none { it.name == "apply" }, "the java plugin is never applied by this call")
    }

    @Test
    fun `a helper given an assignment lambda is not inlined and keeps the assignments`() {
        val plugin = pluginOf(
            "fun LibraryExtension.configureBlock(block: LibraryExtension.() -> Unit) { block() }",
            "with(target) { configureBlock { compileSdk = 35 } }",
        )

        val call = plugin.apply.single { it.name == "configureBlock" }

        assertFalse(call.inlined)
        assertEquals(mapOf("compileSdk" to "35"), call.assignments)
        assertEquals(listOf("configureBlock"), plugin.notInlined)
    }

    @Test
    fun `an omitted literal default is bound to its value`() {
        val plugin = pluginOf(
            "fun Project.addDeps(notation: String = \"g:a:1\") { dependencies.add(\"implementation\", notation) }",
            "with(target) { addDeps() }",
        )

        val call = plugin.apply.single { it.name == "addDeps" }
        val binding = call.body.single { it.name == "val" && it.arguments.first().literal == "notation" }

        assertEquals(listOf("notation", "g:a:1"), binding.literals())
        assertEquals(listOf("String"), binding.typeArguments)
    }

    @Test
    fun `a helper inherited from a superclass is inlined`() {
        val source = """
            package acme

            open class Base {
                fun setup(project: Project) { project.plugins.apply("java") }
            }

            class ConventionPlugin : Base(), Plugin<Project> {
                override fun apply(target: Project) {
                    setup(target)
                }
            }
        """.trimIndent()
        val plugin = fixture.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt")
            .pluginClasses.single()

        val call = plugin.apply.single { it.name == "setup" }

        assertTrue(call.inlined)
        assertTrue(call.body.any { it.name == "apply" })
    }

    @Test
    fun `an infix call with a lambda argument is not the overload without one`() {
        val plugin = pluginOf(
            """
            infix fun Unit.tag(label: String) {}
            fun Project.setup(): Unit { plugins.apply("java") }
            fun Project.setup(action: () -> Unit): Unit { action() }
            """.trimIndent(),
            "with(target) { setup {} tag \"x\" }",
        )

        val call = plugin.apply.single { it.name == "setup" }

        assertTrue(call.body.none { it.name == "apply" }, "the java plugin is never applied by this call")
    }

    @Test
    fun `a private top level function in another file cannot replace an imported call`() {
        val plugin = fixture.ofSourceTexts(
            "Hidden.kt" to """
                package acme
                private fun configure(project: Project) { project.plugins.apply("java") }
            """.trimIndent(),
            "ConventionPlugin.kt" to """
                package acme
                import library.configure
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { configure(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()

        val call = plugin.apply.single { it.name == "configure" }

        assertFalse(call.inlined)
        assertEquals(emptyList(), call.body)
        assertEquals(emptyList(), plugin.notInlined)
    }

    @Test
    fun `a public helper cannot inline another files private helper`() {
        val plugin = fixture.ofSourceTexts(
            "Helpers.kt" to """
                package acme
                import library.configure
                fun setup(project: Project) { configure(project) }
            """.trimIndent(),
            "ConventionPlugin.kt" to """
                package acme
                private fun configure(project: Project) { project.plugins.apply("java") }
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()

        val setup = plugin.apply.single { it.name == "setup" }
        val configure = setup.body.single { it.name == "configure" }

        assertTrue(setup.inlined)
        assertFalse(configure.inlined)
        assertEquals(emptyList(), configure.body)
        assertEquals(emptyList(), plugin.notInlined)
    }
}
