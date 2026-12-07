package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReferenceMemberOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `an override does not collapse the reference candidates with matching parameter names`() {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                package acme
                open class Base {
                    open fun setup(project: Project, config: String) { project.plugins.apply("base-string") }
                    fun setup(project: Project, config: Int) { project.plugins.apply("base-int") }
                }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun setup(project: Project, config: String) { project.plugins.apply("override-string") }
                    override fun apply(target: Project) { setup(target, 1) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val setup = plugin.apply.single { it.name == "setup" }

        assertEquals(false, setup.inlined)
        assertEquals(emptyList(), setup.body)
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    @Test
    fun `an inherited body cannot call an undeclared subclass helper`() {
        val plugin = fixture.ofSourceTexts(
            "Base.kt" to """
                package acme
                import external.setup
                open class Base {
                    fun configure(project: Project) { setup(project) }
                }
            """.trimIndent(),
            "ConventionPlugin.kt" to """
                package acme
                class ConventionPlugin : Base(), Plugin<Project> {
                    fun setup(project: Project) { project.plugins.apply("unrelated") }
                    override fun apply(target: Project) { configure(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val configure = plugin.apply.single { it.name == "configure" }
        val setup = configure.body.single { it.name == "setup" }

        assertEquals(true, configure.inlined)
        assertEquals(false, setup.inlined)
        assertEquals(emptyList(), setup.body)
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    @Test
    fun `a private superclass helper leaves the call without a candidate`() {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                package acme
                open class Base {
                    private fun setup(project: Project) { project.plugins.apply("unrelated") }
                }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val setup = plugin.apply.single { it.name == "setup" }

        assertEquals(false, setup.inlined)
        assertEquals(emptyList(), setup.body)
        assertEquals(emptyList(), plugin.notInlined)
    }

    @Test
    fun `an imported inherited object helper retains the base lexical scope`() {
        val plugin = fixture.ofSourceTexts(
            "Helpers.kt" to """
                package conventions
                import external.setup
                open class Base {
                    fun configure(project: Project) { setup(project) }
                }
                object Helpers : Base() {
                    fun setup(project: Project) { project.plugins.apply("unrelated") }
                }
            """.trimIndent(),
            "ConventionPlugin.kt" to """
                package acme
                import conventions.Helpers.configure
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { configure(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val configure = plugin.apply.single { it.name == "configure" }
        val setup = configure.body.single { it.name == "setup" }

        assertEquals(true, configure.inlined)
        assertEquals(false, setup.inlined)
        assertEquals(emptyList(), setup.body)
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    @Test
    fun `an inherited body retains its own private member`() {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                package acme
                open class Base {
                    fun configure(project: Project) { setup(project) }
                    private fun setup(project: Project) { project.plugins.apply("java") }
                }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun apply(target: Project) { configure(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val configure = plugin.apply.single { it.name == "configure" }
        val setup = configure.body.single { it.name == "setup" }

        assertEquals(true, configure.inlined)
        assertEquals(true, setup.inlined)
        assertEquals(listOf("val", "apply"), setup.body.map { it.name })
        assertEquals(listOf("java"), setup.body.last().literals())
        assertEquals(emptyList(), plugin.notInlined)
    }

    @Test
    fun `a private superclass namesake does not hide a visible helper`() {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                package acme
                fun setup(project: Project) { project.plugins.apply("java") }
                open class Base {
                    private fun setup(project: Project) { project.plugins.apply("unrelated") }
                }
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val setup = plugin.apply.single { it.name == "setup" }

        assertEquals(true, setup.inlined)
        assertEquals(listOf("val", "apply"), setup.body.map { it.name })
        assertEquals(listOf("java"), setup.body.last().literals())
        assertEquals(emptyList(), plugin.notInlined)
    }

    @Test
    fun `an inlined top level helper retains private helpers of its own file`() {
        val plugin = fixture.ofSourceTexts(
            "Helpers.kt" to """
                package acme
                fun configure(project: Project) { setup(project) }
                private fun setup(project: Project) { project.plugins.apply("java") }
            """.trimIndent(),
            "ConventionPlugin.kt" to """
                package acme
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { configure(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val configure = plugin.apply.single { it.name == "configure" }
        val setup = configure.body.single { it.name == "setup" }

        assertEquals(true, configure.inlined)
        assertEquals(true, setup.inlined)
        assertEquals(listOf("val", "apply"), setup.body.map { it.name })
        assertEquals(listOf("java"), setup.body.last().literals())
        assertEquals(emptyList(), plugin.notInlined)
    }

    @Test
    fun `a nested plugin retains private helpers of its enclosing lexical scope`() {
        val helper = "private fun setup(project: Project) { project.plugins.apply(\"java\") }"
        listOf(helper, "companion object { $helper }").forEach { member ->
            val plugin = fixture.ofSourceTexts(
                "ConventionPlugin.kt" to """
                    package acme
                    class Holder {
                        $member
                        inner class ConventionPlugin : Plugin<Project> {
                            override fun apply(target: Project) { setup(target) }
                        }
                    }
                """.trimIndent(),
            ).getValue("ConventionPlugin.kt").pluginClasses.single()
            val setup = plugin.apply.single { it.name == "setup" }

            assertEquals("acme.Holder\$ConventionPlugin", plugin.name)
            assertEquals(true, setup.inlined)
            assertEquals(listOf("val", "apply"), setup.body.map { it.name })
            assertEquals(listOf("java"), setup.body.last().literals())
            assertEquals(emptyList(), plugin.notInlined)
        }
    }
}
