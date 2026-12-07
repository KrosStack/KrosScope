package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeBindingTest {
    @Test
    fun `a trailing lambda supplies the last parameter after a vararg`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String, action: () -> Unit) { action() }",
            call = "quote(\"a\") {}",
            helper = "fun quote(text: String, action: () -> Unit) { action() }",
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `a named then positional argument cannot supply the same member parameter twice`() {
        val findings = findingsForMemberCall(
            member = "fun quote(prefix: Int = 0, count: String) = count.repeat(prefix)",
            call = "quote(count = \"a\", \"b\")",
            helper = "fun quote(count: String, other: String) = count + other",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `positional binding accepts empty and ordered argument lists`() {
        val calls = listOf("quote()", "quote(\"a\")", "quote(\"a\", 2)")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(text: String = \"\", count: Int = 1) = text.repeat(count)",
                call = call,
                helper = "fun quote(text: String = \"\", count: Int = 1) = text.repeat(count)",
            )

            assertEquals(1, findings.size, call)
        }
    }

    @Test
    fun `named binding accepts reordered and position preserving mixed arguments`() {
        val calls = listOf(
            "quote(count = 2, text = \"a\")",
            "quote(text = \"a\", 2)",
            "quote(\"a\", count = 2)",
        )

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(text: String, count: Int) = text.repeat(count)",
                call = call,
                helper = "fun quote(text: String, count: Int) = text.repeat(count)",
            )

            assertEquals(1, findings.size, call)
        }
    }

    @Test
    fun `vararg binding accepts zero one and many elements before a named parameter`() {
        val calls = listOf("quote(suffix = 2)", "quote(\"a\", suffix = 2)", "quote(\"a\", \"b\", suffix = 2)")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(vararg text: String, suffix: Int) = text.size + suffix",
                call = call,
                helper = "fun quote(vararg text: String, suffix: Int) = text.size + suffix",
            )

            assertEquals(1, findings.size, call)
        }
    }

    @Test
    fun `trailing lambda binding accepts an empty vararg and omitted defaults`() {
        val calls = listOf("quote {}", "quote(\"a\", \"b\") {}", "quote(suffix = 2) {}")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(vararg text: String, suffix: Int = 0, action: () -> Unit) { action() }",
                call = call,
                helper = "fun quote(vararg text: String, suffix: Int = 0, action: () -> Unit) { action() }",
            )

            assertEquals(1, findings.size, call)
        }
    }

    @Test
    fun `a named lambda can supply the last parameter after a vararg`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String, action: () -> Unit) { action() }",
            call = "quote(\"a\", action = {})",
            helper = "fun quote(text: String, action: () -> Unit) { action() }",
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `a final vararg accepts zero one and many elements`() {
        val calls = listOf("quote()", "quote(\"a\")", "quote(\"a\", \"b\")")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(vararg text: String) = text.size",
                call = call,
                helper = "fun quote(vararg text: String) = text.size",
            )

            assertEquals(1, findings.size, call)
        }
    }

    @Test
    fun `a trailing lambda skips default parameters before the final parameter`() {
        val findings = findingsForMemberCall(
            member = "fun quote(text: String = \"\", action: () -> Unit) { action() }",
            call = "quote {}",
            helper = "fun quote(action: () -> Unit) { action() }",
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `an accepted overload hides the private function even when another overload is unknown`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(text: String) = text
                fun <T> quote(text: T) = text
                fun first() = quote("a")
            }

            class Beta {
                fun quote(text: String) = text
                fun <T> quote(text: T) = text
                fun first() = quote("b")
            }

            private fun quote(text: String) = text
            """,
        )

        assertEquals(1, findings.size)
    }
}
