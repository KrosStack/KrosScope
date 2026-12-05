package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeNamedArgumentsTest {
    @Test
    fun `a named argument is checked against the member parameter of that name`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(text: String = "", count: Int) = text.repeat(count)
                fun first() = quote(count = "a")
            }

            class Beta {
                fun quote(text: String = "", count: Int) = text.repeat(count)
                fun first() = quote(count = "b")
            }

            private fun quote(count: String) = count
            """,
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `reordered named arguments still let an applicable member shadow a private function`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(text: String, count: Int) = text.repeat(count)
                fun first() = quote(count = 1, text = "a")
            }

            class Beta {
                fun quote(text: String, count: Int) = text.repeat(count)
                fun first() = quote(count = 2, text = "b")
            }

            private fun quote(count: Int, text: String) = text.repeat(count)
            """,
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `an unknown argument name cannot bind to a member parameter by position`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(text: String) = text
                fun first() = quote(count = "a")
            }

            class Beta {
                fun quote(text: String) = text
                fun first() = quote(count = "b")
            }

            private fun quote(count: String) = count
            """,
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a named argument does not supply an omitted required member parameter`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun quote(text: String, count: String = "") = text + count
                fun first() = quote(count = "a")
            }

            class Beta {
                fun quote(text: String, count: String = "") = text + count
                fun first() = quote(count = "b")
            }

            private fun quote(count: String) = count
            """,
        )

        assertEquals(emptyList(), findings)
    }
}
