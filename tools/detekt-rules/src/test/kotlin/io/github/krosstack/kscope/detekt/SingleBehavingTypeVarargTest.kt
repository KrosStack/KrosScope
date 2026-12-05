package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeVarargTest {
    @Test
    fun `a non-final vararg member accepts every positional argument before a named suffix`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(vararg text: String, suffix: String = "") = text.joinToString() + suffix
                fun first() = quote("a", "b", "c", suffix = "!")
            }

            class Beta {
                fun quote(vararg text: String, suffix: String = "") = text.joinToString() + suffix
                fun first() = quote("a", "b", "c", suffix = "!")
            }

            private fun quote(vararg text: String, suffix: String = "") = text.joinToString() + suffix
            """,
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `positional arguments bind to a middle vararg instead of the differently typed suffix`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(prefix: Int, vararg text: String, suffix: Int) = prefix + text.size + suffix
                fun first() = quote(1, "a", "b", suffix = 2)
            }

            class Beta {
                fun quote(prefix: Int, vararg text: String, suffix: Int) = prefix + text.size + suffix
                fun first() = quote(1, "a", "b", suffix = 2)
            }

            private fun quote(prefix: Int, vararg text: String, suffix: Int) = prefix + text.size + suffix
            """,
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `positional vararg arguments do not supply a required member suffix`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(vararg text: String, suffix: String) = text.joinToString() + suffix
                fun first() = quote("a", "b")
            }

            class Beta {
                fun quote(vararg text: String, suffix: String) = text.joinToString() + suffix
                fun first() = quote("a", "b")
            }

            private fun quote(vararg text: String) = text.joinToString()
            """,
        )

        assertEquals(emptyList(), findings)
    }
}
