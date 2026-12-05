package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.WorkerIdentity
import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.analyze
import io.github.krosstack.kscope.analyzer.kotlin.worker.declare.SyntaxFactPass
import io.github.krosstack.kscope.analyzer.kotlin.worker.symbols
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmOverloadParameterFactsTest {
    @Test
    fun `required and optional parameters are recorded from Kotlin syntax`() {
        assertDefaults(
            "@JvmOverloads fun task(title: String, priority: Int, dueAt: Long? = null) {}",
            "001",
        )
    }

    @Test
    fun `comparisons generic calls and backticked names in defaults retain exact parameter positions`() {
        assertDefaults(
            """
            fun `value,(<=>)`() = 0
            @JvmOverloads fun task(
                required: String,
                comparison: Boolean = 1 < 2,
                generic: Map<String, List<Int>> = emptyMap<String, List<Int>>(),
                `parameter,(=)`: Int = `value,(<=>)`(),
            ) {}
            """.trimIndent(),
            "0111",
        )
    }

    @Test
    fun `extension receiver is a required slot preceding value parameters`() {
        assertDefaults("@JvmOverloads fun String.task(flags: Int = 0) {}", "01")
    }

    @Test
    fun `an annotated function without defaults records every required parameter`() {
        assertDefaults("@JvmOverloads fun task(title: String, priority: Int) {}", "00")
    }

    @Test
    fun `primary and secondary constructors record their own parameter defaults`() {
        TemporarySources().use { sources ->
            val module = sources.module(
                "Tasks.kt" to """
                    class Tasks @JvmOverloads constructor(title: String, flags: Int = 0) {
                        @JvmOverloads constructor(title: String, priority: Long, enabled: Boolean = true) : this(title)
                    }
                """.trimIndent(),
            )
            val defaults = analyze(module).symbols().filter { it.kind.id == "kotlin.constructor" }
                .map { it.attributes["kotlin.parameter-defaults"] }.sortedBy { it }

            assertEquals(listOf("001", "01"), defaults)
        }
    }

    @Test
    fun `syntax and resolving producers preserve the same defaults including aliases and nontrailing defaults`() {
        TemporarySources().use { sources ->
            val module = sources.module(
                "Tasks.kt" to "import kotlin.jvm.JvmOverloads as Overloads\n" +
                    "@Overloads fun task(title: String = \"\", priority: Int, dueAt: Long? = null) {}",
            )
            val resolved = analyze(module).symbols().single { it.name == "task" }
            val syntax = ScriptParser().use {
                SyntaxFactPass(WorkerIdentity.producer, it).batchSequence(listOf(module)).toList()
                    .symbols().single { symbol -> symbol.name == "task" }
            }

            assertEquals(
                listOf("101", "101"),
                listOf(resolved, syntax).map { it.attributes["kotlin.parameter-defaults"] },
            )
        }
    }

    @Test
    fun `a malformed parameter list cannot establish default facts`() {
        assertDefaults("@JvmOverloads fun task(title: String, flags: Int = ) {}", "unresolved")
    }

    private fun assertDefaults(text: String, expected: String) {
        TemporarySources().use { sources ->
            val method = analyze(sources.module("Tasks.kt" to text)).symbols().single { it.name == "task" }

            assertEquals(expected, method.attributes["kotlin.parameter-defaults"])
        }
    }
}
