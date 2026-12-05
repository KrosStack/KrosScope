package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.SourceSymbols
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import org.jetbrains.kotlin.psi.KtClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class StarImportIdentityTest {
    @Test
    fun `same spelled type parameters in different lexical scopes have different identities`() {
        ScriptParser().use { parser ->
            val file = parser.parse(
                "Types.kt",
                """
                    import org.gradle.api.*
                    import org.gradle.kotlin.dsl.*
                    class First<Project>(val value: Project)
                    class Second<Project>(val value: Project)
                """.trimIndent(),
            )
            val symbols = SourceSymbols(listOf(file))
            val identities = file.declarations.filterIsInstance<KtClass>().map {
                symbols.typeIdentity(it.primaryConstructorParameters.single().typeReference)
            }

            assertNotNull(identities.first())
            assertNotNull(identities.last())
            assertNotEquals(identities.first(), identities.last())
        }
    }

    @Test
    fun `multiple star imports preserve the Project entry point`() {
        assertEntry("Project")
    }

    @Test
    fun `multiple star imports preserve a Settings entry point`() {
        assertEntry("Settings", "import org.gradle.api.initialization.*")
    }

    @Test
    fun `nullable star imported target types retain their identity`() {
        assertEntry("Project?")
    }

    @Test
    fun `generic star imported target types retain their identity`() {
        assertEntry("Container<Project>")
    }

    @Test
    fun `a type alias preserves an unresolved star imported identity`() {
        assertEntry("Target", "typealias Target = Project", "Project")
    }

    @Test
    fun `override pairs remain ambiguous with star imported parameter types`() {
        val source = """
            import org.gradle.api.*
            import org.gradle.kotlin.dsl.*
            open class Base {
                open fun setup(project: Project) { project.plugins.apply("application") }
            }
            class ConventionPlugin : Base(), Plugin<Project> {
                override fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()

        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        assertEquals(false, plugin.apply.single { it.name == "setup" }.inlined)
        assertEquals(listOf("setup"), plugin.notInlined)
    }

    @Test
    fun `different star import scopes do not equate override parameter types`() {
        val plugin = """
            import org.gradle.api.*
            import two.*
            class ConventionPlugin : Base(), Plugin<org.gradle.api.Project> {
                override fun setup(project: org.gradle.api.Project, config: Config) { project.plugins.apply("java") }
                override fun apply(target: org.gradle.api.Project) { setup(target, value) }
            }
        """.trimIndent()
        val base = """
            import org.gradle.api.*
            import one.*
            open class Base {
                open fun setup(project: org.gradle.api.Project, config: Config) { project.plugins.apply("application") }
            }
        """.trimIndent()
        val outline = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to plugin, "Base.kt" to base)
                .getValue("ConventionPlugin.kt").pluginClasses.single()
        }

        assertEquals(false, outline.apply.single { it.name == "setup" }.inlined)
        assertEquals(listOf("setup"), outline.notInlined)
    }

    @Test
    fun `an unresolved star imported name cannot match a qualified type by spelling`() {
        val source = """
            import org.gradle.api.*
            import other.*
            class ConventionPlugin : Plugin<Project> {
                override fun apply(target: other.Project) { target.plugins.apply("java") }
            }
        """.trimIndent()
        val outline = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }

        assertEquals(emptyList(), outline.apply)
        assertEquals(listOf("apply"), outline.notInlined)
    }

    private fun assertEntry(type: String, extra: String = "", parameter: String = type) {
        val source = """
            import org.gradle.api.*
            import org.gradle.kotlin.dsl.*
            $extra
            class ConventionPlugin : Plugin<$type> {
                override fun apply(target: $parameter) { target.plugins.apply("java") }
            }
        """.trimIndent()

        assertApplications(source)
    }

    private fun assertApplications(source: String) {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val calls = plugin.apply.flatMap { if (it.inlined) it.body else listOf(it) }

        assertEquals(listOf("java"), calls.filter { it.name == "apply" }.flatMap { it.literals() })
        assertEquals(emptyList(), plugin.notInlined)
    }
}
