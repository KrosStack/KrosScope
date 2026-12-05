package io.github.krosstack.kscope.detekt

import dev.detekt.api.Finding
import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypePackageScopeTest {
    @Test
    fun `an unrelated wildcard import keeps package qualified calls shared`() {
        val findings = findingsFor(setup = "import kotlin.math.*")

        assertEquals(0, findings.size)
    }

    @Test
    fun `an unrelated function parameter keeps package qualified calls shared`() {
        val findings = findingsFor(setup = "fun unrelated(p: String) = p")

        assertEquals(0, findings.size)
    }

    @Test
    fun `a sibling member parameter keeps package qualified calls shared`() {
        val findings = findingsFor(second = "fun second(p: String) = p")

        assertEquals(0, findings.size)
    }

    @Test
    fun `a sibling block binding keeps package qualified calls shared`() {
        val findings = findingsFor(second = "fun second() { val p = Receiver(); p.quote(\"other\") }")

        assertEquals(0, findings.size)
    }

    @Test
    fun `a later local binding keeps the earlier package qualified call shared`() {
        val findings = findingsFor(
            first = "fun first() { p.quote(\"text\"); val p = Receiver(); p.quote(\"other\") }",
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `a loop variable keeps a package qualified call in its range shared`() {
        val findings = findingsFor(first = "fun first() { for (p in listOf(p.quote(\"text\"))) { p.length } }")

        assertEquals(0, findings.size)
    }

    @Test
    fun `a parameter named after the package keeps the private function shared`() {
        val findings = findingsFor(first = "fun first(p: Receiver) = p.quote(\"text\")")

        assertEquals(0, findings.size)
    }

    @Test
    fun `a local binding named after the package keeps the private function shared`() {
        val findings = findingsFor(first = "fun first() { val p = Receiver(); p.quote(\"text\") }")

        assertEquals(0, findings.size)
    }

    @Test
    fun `a member binding named after the package keeps the private function shared`() {
        val findings = findingsFor(second = "val p = Receiver(); fun second() = Unit")

        assertEquals(0, findings.size)
    }

    @Test
    fun `nested bindings named after the package keep the private function shared`() {
        val functions = listOf(
            "fun first() = listOf(Receiver()).map { p -> p.quote(\"text\") }",
            "fun first() = listOf(listOf(Receiver())).map { (p) -> p.quote(\"text\") }",
            "fun first() { val (p) = listOf(Receiver()); p.quote(\"text\") }",
            "fun first() { for (p in listOf(Receiver())) { p.quote(\"text\") } }",
        )
        for (function in functions) {
            val findings = findingsFor(first = function)

            assertEquals(0, findings.size, function)
        }
    }

    private fun findingsFor(
        setup: String = "",
        first: String = "fun first() = p.quote(\"text\")",
        second: String = "fun second() = Unit",
    ): List<Finding> = findingsIn(
        """
        package p

        $setup

        class Alpha {
            $first
            $second
        }

        class Beta {
            fun first() = p.quote("text")
            fun second() = Unit
        }

        private class Receiver { fun quote(text: String) = text }
        private fun quote(text: String) = text
        """,
    )
}
