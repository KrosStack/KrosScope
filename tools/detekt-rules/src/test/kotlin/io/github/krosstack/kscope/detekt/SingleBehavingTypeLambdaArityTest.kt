package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeLambdaArityTest {
    @Test
    fun `a one parameter lambda does not hide a shared helper behind a two parameter member`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String, suffix: Int = 0, action: (Int, Int) -> Unit) { action(1, 2) }",
            call = "quote(\"a\", \"b\") { value -> println(value) }",
            helper = "fun quote(vararg text: String, action: (Int) -> Unit) { action(1) }",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `parenthesized positional and named lambdas preserve incompatible member arity`() {
        val calls = listOf("quote({ value -> println(value) })", "quote(action = { value -> println(value) })")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(action: (Int, Int) -> Unit) { action(1, 2) }",
                call = call,
                helper = "fun quote(action: (Int) -> Unit) { action(1) }",
            )

            assertEquals(emptyList(), findings, call)
        }
    }

    @Test
    fun `implicit lambda parameters leave multi parameter members unknown`() {
        val calls = listOf("quote { println(it) }", "quote {}", "quote({ println(it) })")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(action: (Int, Int) -> Unit) { action(1, 2) }",
                call = call,
                helper = "fun quote(action: (Int) -> Unit) { action(1) }",
            )

            assertEquals(emptyList(), findings, call)
        }
    }

    @Test
    fun `an explicit empty lambda parameter list leaves a one parameter member unknown`() {
        val findings = findingsForMemberCall(
            member = "fun quote(action: (Int) -> Unit) { action(1) }",
            call = "quote { -> println(1) }",
            helper = "fun quote(action: () -> Unit) { action() }",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `plain function types accept matching explicit and implicit lambda parameter counts`() {
        val cases = listOf(
            "() -> Unit" to "{ -> println(1) }",
            "() -> Unit" to "{}",
            "(Int) -> Unit" to "{ value -> println(value) }",
            "(Int) -> Unit" to "{ println(it) }",
            "(Int) -> Unit" to "{}",
            "(Int, Int) -> Unit" to "{ left, right -> println(left + right) }",
        )

        cases.forEach { (type, lambda) ->
            val findings = findingsForMemberCall(
                member = "fun quote(action: $type) = action",
                call = "quote($lambda)",
                helper = "fun quote(action: $type) = action",
            )

            assertEquals(1, findings.size, "$type: $lambda")
        }
    }
}
