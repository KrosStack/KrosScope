package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeUnknownBindingTest {
    @Test
    fun `a spread argument leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String) = text.size",
            call = "quote(*text)",
            helper = "fun quote(vararg text: String) = text.size",
            setup = "val text = arrayOf(\"a\")",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a function parameter receiving a non-lambda leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(action: () -> Unit) { action() }",
            call = "quote(action)",
            helper = "fun quote(action: () -> Unit) { action() }",
            setup = "val action: () -> Unit = {}",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a generic member leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun <T> quote(text: T) = text",
            call = "quote(\"a\")",
            helper = "fun quote(text: String) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a member extension leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun String.quote() = this",
            call = "quote()",
            helper = "fun quote() = \"a\"",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a non-literal expression leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(text: String) = text",
            call = "quote(text)",
            helper = "fun quote(text: String) = text",
            setup = "val text = \"a\"",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `an unresolved declared type leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(text: CharSequence) = text",
            call = "quote(\"a\")",
            helper = "fun quote(text: String) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a named vararg array leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg text: String) = text.size",
            call = "quote(text = arrayOf(\"a\"))",
            helper = "fun quote(vararg text: String) = text.size",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a trailing lambda targeting a vararg leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(vararg actions: () -> Unit) = actions.size",
            call = "quote {}",
            helper = "fun quote(action: () -> Unit) { action() }",
        )

        assertEquals(emptyList(), findings)
    }
}
