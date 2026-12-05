package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeExtensionTest {
    @Test
    fun `receiver calls can share a private property with a receiver function type`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first() = "a".quote()
                fun second() = Unit
            }

            class Beta {
                fun first() = "b".quote()
                fun second() = Unit
            }

            private val quote: String.() -> String = { this }
            """,
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `receiver calls can share a private extension function`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first() = "a".quoted()
                fun second() = Unit
            }

            class Beta {
                fun first() = "b".quoted()
                fun second() = Unit
            }

            private fun String.quoted() = this
            """,
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `receiver properties can share a private extension property`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first() = "a".quoted
                fun second() = Unit
            }

            class Beta {
                fun first() = "b".quoted
                fun second() = Unit
            }

            private val String.quoted get() = this
            """,
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `bound callable references can share a private extension function`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first() = "a"::quoted
                fun second() = Unit
            }

            class Beta {
                fun first() = "b"::quoted
                fun second() = Unit
            }

            private fun String.quoted() = this
            """,
        )

        assertEquals(0, findings.size)
    }
}
