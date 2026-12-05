package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeRejectedBindingTest {
    @Test
    fun `binding rejects a name absent from the member`() {
        val findings = findingsForMemberCall(
            member = "fun quote(count: Int = 0) = count",
            call = "quote(text = \"a\")",
            helper = "fun quote(text: String) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `binding rejects a required parameter omitted by a named argument`() {
        val findings = findingsForMemberCall(
            member = "fun quote(prefix: String, text: String = \"\") = prefix + text",
            call = "quote(text = \"a\")",
            helper = "fun quote(text: String) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `binding rejects excess positional arguments`() {
        val findings = findingsForMemberCall(
            member = "fun quote(text: String) = text",
            call = "quote(\"a\", \"b\")",
            helper = "fun quote(text: String, other: String) = text + other",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `binding rejects positional vararg elements that leave a required suffix missing`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String, count: Int) = text.size + count",
            call = "quote(\"a\", \"b\")",
            helper = "fun quote(vararg text: String) = text.size",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `binding rejects incompatible literal types`() {
        val calls = listOf("quote(\"a\")", "quote(true)", "quote('a')", "quote(1.0)", "quote(null)")

        calls.forEach { call ->
            val findings = findingsForMemberCall(
                member = "fun quote(count: Int) = count",
                call = call,
                helper = "fun quote(value: Any?) = value",
            )

            assertEquals(emptyList(), findings, call)
        }
    }

    @Test
    fun `a trailing lambda cannot supply a parameter already supplied by name`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String, action: () -> Unit) { action() }",
            call = "quote(action = {}) {}",
            helper = "fun quote(action: () -> Unit, other: () -> Unit) { action(); other() }",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a named vararg cannot bind a parameter already supplied by positional elements`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String) = text.size",
            call = "quote(\"a\", text = arrayOf(\"b\"))",
            helper = "fun quote(other: String, text: Array<String>) = other + text.size",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a named argument ends positional binding to a vararg`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String, suffix: Int) = text.size + suffix",
            call = "quote(\"a\", suffix = 1, \"b\")",
            helper = "fun quote(text: String, suffix: Int, other: String) = text + suffix + other",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a positional argument cannot follow reordered named member arguments`() {
        val findings = findingsForMemberCall(
            member = "fun quote(prefix: String, count: String, suffix: String) = prefix + count + suffix",
            call = "quote(count = \"a\", prefix = \"b\", \"c\")",
            helper = "fun quote(count: String, prefix: String, other: String) = count + prefix + other",
        )

        assertEquals(emptyList(), findings)
    }
}
