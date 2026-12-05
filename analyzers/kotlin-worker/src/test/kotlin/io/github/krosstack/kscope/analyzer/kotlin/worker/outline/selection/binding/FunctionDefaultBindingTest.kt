package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.HelperInheritance
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.SourceSymbols
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNamedFunction
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FunctionDefaultBindingTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() = fixture.close()

    @Test
    fun `scope free defaults retain their literal structures`() {
        val values = bindings(
            """
            fun Project.setup(text: String = "g:a:1", number: Int = -2, flag: Boolean = true,
                other: Boolean = false, fraction: Double = 1.5, escaped: String = "a\tb") {}
            """.trimIndent(),
            "setup()",
        ).values.map { it.arguments[1] }

        assertEquals(listOf("g:a:1", "-2", "true", "false", "1.5", "a\tb"), values.map { it.literal })
        assertEquals(
            listOf(
                ScriptLiteralKind.STRING,
                ScriptLiteralKind.NUMBER,
                ScriptLiteralKind.BOOLEAN,
                ScriptLiteralKind.BOOLEAN,
                ScriptLiteralKind.NUMBER,
                ScriptLiteralKind.STRING,
            ),
            values.map { (it.structure as ScriptExpression.Literal).kind },
        )
    }

    @Test
    fun `an explicit argument wins over its default`() {
        val values = bindings(
            "fun Project.setup(notation: String = \"g:a:1\", marker: Int = 1) {}",
            "setup(\"g:b:2\")",
        )

        assertEquals("g:b:2", values.getValue("notation").arguments[1].literal)
        assertEquals("1", values.getValue("marker").arguments[1].literal)
    }

    @Test
    fun `a middle parameter omitted between named arguments takes its default`() {
        val values = bindings(
            "fun Project.setup(first: Int, notation: String = \"g:a:1\", last: Boolean) {}",
            "setup(last = true, first = 2)",
        )

        assertEquals(listOf("first", "notation", "last"), values.keys.toList())
        assertEquals(listOf("2", "g:a:1", "true"), values.values.map { it.arguments[1].literal })
        assertTrue(values.values.all { it.arguments[1].name == null })
    }

    @Test
    fun `an inherited helper reads the default from its declaring file`() {
        val plugin = fixture.ofSourceTexts(
            "Base.kt" to """
                open class Base {
                    fun setup(project: Project, notation: String = "g:a:1") {
                        project.dependencies.add("implementation", notation)
                    }
                }
            """.trimIndent(),
            "ConventionPlugin.kt" to """
                class ConventionPlugin : Base(), Plugin<Project> {
                    override fun apply(target: Project) { setup(target) }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val helper = plugin.apply.single { it.name == "setup" }
        val notation = helper.body.single { it.name == "val" && it.arguments.first().literal == "notation" }

        assertTrue(helper.inlined)
        assertEquals("g:a:1", notation.arguments[1].literal)
        assertEquals(helper.range, notation.range)
    }

    @Test
    fun `an override retains the base parameter that declares its default, and none when bases disagree`() {
        ScriptParser().use { parser ->
            val base = parser.parse("Base.kt", "open class Base { open fun setup(x: String = \"g:a:1\") {} }")
            val derived = parser.parse(
                "Derived.kt",
                "class Derived : Base() { override fun setup(x: String) {} }",
            )
            val declaration = (base.declarations.single() as KtClass).declarations.single() as KtNamedFunction
            val override = (derived.declarations.single() as KtClass).declarations.single() as KtNamedFunction
            val inheritance = HelperInheritance(SourceSymbols(listOf(base, derived)))

            assertEquals(mapOf(0 to declaration.valueParameters.single()), inheritance.defaults(override))

            val overloads = parser.parse(
                "Overloads.kt",
                "open class Overloads { open fun setup(p: Project, x: String = \"g:real:1\") {}\n" +
                    "open fun setup(p: Project, x: CharSequence = \"g:wrong:1\") {} }",
            )
            val chosen = parser.parse(
                "Chosen.kt",
                "class Chosen : Overloads() { override fun setup(p: Project, x: String) {} }",
            )
            val chosenOverride = (chosen.declarations.single() as KtClass).declarations.single() as KtNamedFunction
            val ambiguous = HelperInheritance(SourceSymbols(listOf(overloads, chosen))).defaults(chosenOverride)

            assertEquals(mapOf(1 to null), ambiguous)
        }
    }

    @Test
    fun `defaults that need the callee scope stay unvalued`() {
        val values = bindings(
            """
            const val BASE = "g:a:1"
            fun Project.setup(a: Int = 1, b: Int = a + 1, x: String = BASE,
                owner: Project = this, call: String = choose(), template: String = "${'$'}BASE") {}
            """.trimIndent(),
            "setup()",
        )

        assertEquals("1", values.getValue("a").arguments[1].literal)
        assertEquals(listOf("b", "x", "owner", "call", "template"), values.keys.drop(1))
        values.values.drop(1).forEach { assertEquals(1, it.arguments.size) }
    }

    @Test
    fun `a null default has a value argument without inventing a string literal`() {
        val value = bindings("fun Project.setup(notation: String? = null) {}", "setup()")
            .getValue("notation")

        assertEquals(listOf("String?"), value.typeArguments)
        assertEquals(2, value.arguments.size)
        assertEquals("null", value.arguments[1].expression)
        assertEquals(null, value.arguments[1].literal)
        assertEquals(ScriptExpression.Unknown, value.arguments[1].structure)
    }

    @Test
    fun `a vararg is never assigned its default value`() {
        val values = bindings(
            "fun Project.setup(marker: Int = 1, vararg notation: String = arrayOf(\"g:a:1\")) {}",
            "setup()",
        )

        assertEquals("1", values.getValue("marker").arguments[1].literal)
        assertEquals(1, values.getValue("notation").arguments.size)
    }

    private fun bindings(declarations: String, invocation: String): Map<String, ScriptCall> {
        val plugin = fixture.ofSourceTexts(
            "ConventionPlugin.kt" to """
                $declarations
                class ConventionPlugin : Plugin<Project> {
                    override fun apply(target: Project) { with(target) { $invocation } }
                }
            """.trimIndent(),
        ).getValue("ConventionPlugin.kt").pluginClasses.single()
        val helper = plugin.apply.single { it.name == "setup" }
        assertTrue(helper.inlined)
        return helper.body.filter { it.name == "val" && it.arguments.first().literal != "this" }
            .associateBy { checkNotNull(it.arguments.first().literal) }
    }
}
