package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScriptConditionalOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() = fixture.close()

    @Test
    fun `if announces its full range before flattened calls`() =
        assertStatementControl("if (x) { implementation(\"a:b:1\") }", "if")

    @Test
    fun `when announces its full range before flattened calls`() =
        assertStatementControl("when (x) { else -> implementation(\"a:b:1\") }", "when")

    @Test
    fun `for announces its full range before flattened calls`() =
        assertStatementControl("for (x in xs) { implementation(\"a:b:1\") }", "for")

    @Test
    fun `while announces its full range before flattened calls`() =
        assertStatementControl("while (x) { implementation(\"a:b:1\") }", "while")

    @Test
    fun `do announces its full range before flattened calls`() =
        assertStatementControl("do { implementation(\"a:b:1\") } while (x)", "do")

    @Test
    fun `try announces its full range before flattened calls`() =
        assertStatementControl("try { implementation(\"a:b:1\") } finally { }", "try")

    @Test
    fun `a return or throw in a branch announces itself before the calls after it`() {
        listOf("return@dependencies" to "return", "throw GradleException(\"off\")" to "throw").forEach { (exit, word) ->
            val dependencies = fixture.ofText(
                "build.gradle.kts",
                "dependencies {\n    if (!enabled) $exit\n    implementation(\"a:b:1\")\n}",
            ).calls.single()

            assertEquals(listOf("if", word, "implementation"), dependencies.body.map { it.name }, exit)
        }
        val nested = fixture.ofText(
            "build.gradle.kts",
            "dependencies {\n    run { if (!enabled) return@dependencies }\n    run({ if (!enabled) return@run })\n}",
        ).calls.single()

        assertEquals(
            listOf(listOf("if", "leave"), listOf("if", "return")),
            nested.body.map { run -> run.body.map { it.name } },
        )
    }

    @Test
    fun `a top level conditional announces its range before its calls`() {
        val calls = fixture.ofText(
            "build.gradle.kts",
            "if (x) { apply(plugin = \"java\") }; apply(plugin = \"application\")",
        ).calls

        assertEquals(listOf("if", "apply", "apply"), calls.map { it.name })
        assertTrue(contains(calls[0].range, calls[1].range))
        assertFalse(contains(calls[0].range, calls[2].range))
    }

    private fun assertStatementControl(statement: String, keyword: String) {
        val body = fixture.ofText(
            "build.gradle.kts",
            "dependencies { $statement; implementation(\"c:d:2\") }",
        ).calls.single().body

        assertEquals(listOf(keyword, "implementation", "implementation"), body.map { it.name })
        val marker = body.first()
        assertTrue(marker.arguments.isEmpty() && marker.body.isEmpty() && !marker.hasLambda)
        assertTrue(contains(marker.range, body[1].range))
        assertFalse(contains(marker.range, body[2].range))
    }

    private fun contains(outer: TextRange, inner: TextRange): Boolean =
        outer.startLine == inner.startLine && outer.startColumn <= inner.startColumn &&
            outer.endLine == inner.endLine && outer.endColumn >= inner.endColumn
}
