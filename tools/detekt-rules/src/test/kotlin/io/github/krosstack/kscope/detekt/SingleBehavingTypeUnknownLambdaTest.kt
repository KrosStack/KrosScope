package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeUnknownLambdaTest {
    @Test
    fun `nullable suspend and receiver function types leave lambda binding unknown`() {
        val types = listOf("(() -> Unit)?", "suspend () -> Unit", "String.() -> Unit")

        types.forEach { type ->
            val findings = findingsForMemberCall(
                member = "fun quote(action: $type) = action",
                call = "quote {}",
                helper = "fun quote(action: () -> Unit) = action",
            )

            assertEquals(emptyList(), findings, type)
        }
    }

    @Test
    fun `a destructured lambda parameter leaves member binding unknown`() {
        val findings = findingsForMemberCall(
            member = "fun quote(action: (Pair<Int, Int>) -> Unit) { action(1 to 2) }",
            call = "quote { (left, right) -> println(left + right) }",
            helper = "fun quote(action: (Pair<Int, Int>) -> Unit) { action(1 to 2) }",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `aliases functional interfaces and generic parameter types leave lambda binding unknown`() {
        val cases = listOf(
            "fun quote(action: Action) = action" to "typealias Action = () -> Unit",
            "fun quote(action: Action) = action" to "fun interface Action { fun run() }",
            "fun <T> quote(action: T) = action" to "",
        )

        cases.forEach { (member, declaration) ->
            val findings = findingsIn(
                """
                $declaration
                class Alpha {
                    $member
                    fun first() = quote {}
                }
                class Beta {
                    $member
                    fun first() = quote {}
                }
                private fun quote(action: () -> Unit) = action
                """,
            )

            assertEquals(emptyList(), findings, member)
        }
    }

    @Test
    fun `callable references and anonymous functions leave member binding unknown`() {
        val calls = listOf("quote(::println)", "quote(fun() { println(1) })")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(action: () -> Unit) = action",
                call = call,
                helper = "fun quote(action: () -> Unit) = action",
            )

            assertEquals(emptyList(), findings, call)
        }
    }

    @Test
    fun `a lambda bound to a literal type leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(value: Int) = value",
            call = "quote {}",
            helper = "fun quote(action: () -> Unit) = action",
        )

        assertEquals(emptyList(), findings)
    }
}
