package io.github.krosstack.kscope.detekt

import dev.detekt.api.Finding
import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypePackageTest {
    @Test
    fun `package qualified calls share a private top-level function`() {
        val packages = listOf("p" to "p", "p.nested" to "p . nested", "`when`.nested" to "`when` . nested")
        for ((packageName, qualifier) in packages) {
            val findings = findingsFor("$qualifier.quote(\"text\")", "fun quote(text: String) = text", packageName)

            assertEquals(0, findings.size, packageName)
        }
    }

    @Test
    fun `package qualified properties share a private top-level property`() {
        val findings = findingsFor("p.separator", "val separator = \",\"")

        assertEquals(0, findings.size)
    }

    @Test
    fun `a different package does not share the private function`() {
        val findings = findingsFor("other.quote(\"text\")", "fun quote(text: String) = text")

        assertEquals(1, findings.size)
    }

    @Test
    fun `a receiver named after the package keeps the private function shared`() {
        val findings = findingsFor(
            "p.quote(\"text\")",
            "fun quote(text: String) = text",
            setup = "val p = Receiver(); class Receiver { fun quote(text: String) = text }",
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `an imported receiver named after the package keeps the private function shared`() {
        val findings = findingsFor(
            "p.quote(\"text\")",
            "fun quote(text: String) = text",
            setup = "import other.Receiver as p",
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `a function named after the package keeps package qualified calls shared`() {
        val findings = findingsFor(
            "p.quote(\"text\")",
            "fun quote(text: String) = text",
            setup = "fun p() = Unit",
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `a local initializer keeps its package qualified call shared`() {
        val findings = findingsFor(
            "run { val p = p.quote(\"text\"); p }",
            "fun quote(text: String) = text",
        )

        assertEquals(0, findings.size)
    }

    private fun findingsFor(
        access: String,
        declaration: String,
        packageName: String = "p",
        setup: String = "",
    ): List<Finding> = findingsIn(
        """
        package $packageName

        $setup

        class Alpha {
            fun first() = $access
            fun second() = Unit
        }

        class Beta {
            fun first() = $access
            fun second() = Unit
        }

        private $declaration
        """,
    )
}
