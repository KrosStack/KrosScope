package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeUnknownSyntaxTest {
    @Test
    fun `explicit call type arguments leave the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(text: String) = text",
            call = "quote<String>(\"a\")",
            helper = "fun <T> quote(text: T) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `multiple trailing lambdas leave the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(action: () -> Unit, other: () -> Unit) { action(); other() }",
            call = "quote {} {}",
            helper = "fun quote(action: () -> Unit, other: () -> Unit) { action(); other() }",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `incomplete argument syntax leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(text: String) = text",
            call = "quote(text = )",
            helper = "fun quote(text: String) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `incomplete parameter syntax leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "fun quote(text) = text",
            call = "quote(\"a\")",
            helper = "fun quote(text: String) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a member requiring a context parameter leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "context(text: String) fun quote() = text",
            call = "quote()",
            helper = "fun quote() = \"a\"",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a member requiring a context receiver leaves the private function shared`() {
        val findings = findingsForMemberCall(
            member = "context(String) fun quote() = this@String",
            call = "quote()",
            helper = "fun quote() = \"a\"",
        )

        assertEquals(emptyList(), findings)
    }
}
