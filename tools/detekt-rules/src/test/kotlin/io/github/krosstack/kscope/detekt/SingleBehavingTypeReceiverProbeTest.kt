package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeReceiverProbeTest {
    @Test
    fun `receiver calls do not share a private non-extension quote function`() {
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

            private fun quote() = "private"
            """,
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `receiver calls do not share an unrelated private function`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first() = "a".trim()
                fun second() = Unit
            }

            class Beta {
                fun first() = "b".trim()
                fun second() = Unit
            }

            private fun trim() = Unit
            """,
        )

        assertEquals(1, findings.size)
        assertEquals("Alpha, Beta each have behaviour. Give each its own file.", findings.single().message)
    }

    @Test
    fun `safe receiver calls do not share an unrelated private function`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first(text: String?) = text?.trim()
                fun second() = Unit
            }

            class Beta {
                fun first(text: String?) = text?.trim()
                fun second() = Unit
            }

            private fun trim() = Unit
            """,
        )

        assertEquals(1, findings.size)
    }

    @Test
    fun `receiver properties keep private properties shared as on main`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first() = "a".length
                fun second() = Unit
            }

            class Beta {
                fun first() = "b".length
                fun second() = Unit
            }

            private val length = 0
            """,
        )

        assertEquals(0, findings.size)
    }

    @Test
    fun `bound callable references do not share an unrelated private function`() {
        val findings = findingsIn(
            """
            class Alpha {
                fun first() = "a"::toString
                fun second() = Unit
            }

            class Beta {
                fun first() = "b"::toString
                fun second() = Unit
            }

            private fun toString() = "private"
            """,
        )

        assertEquals(1, findings.size)
    }
}
