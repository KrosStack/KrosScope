package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeUnresolvedContextTest {
    @Test
    fun `a suspend member leaves the private function shared without resolving the calling context`() {
        val findings = findingsForMemberCall(
            member = "suspend fun quote(text: String) = text",
            call = "quote(\"a\")",
            helper = "fun quote(text: String) = text",
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `a declared type named like a literal type leaves member binding unknown`() {
        val declarations = listOf("typealias String = Int", "class String")

        declarations.forEach { declaration ->
            val findings = findingsIn(
                """
                $declaration
                class Alpha {
                    fun quote(text: String) = text
                    fun first() = quote("a")
                }
                class Beta {
                    fun quote(text: String) = text
                    fun first() = quote("b")
                }
                private fun quote(text: kotlin.String) = text
                """,
            )

            assertEquals(emptyList(), findings, declaration)
        }
    }

    @Test
    fun `an enclosing type parameter named like a literal type leaves member binding unknown`() {
        val findings = findingsIn(
            """
            class Alpha<String> {
                fun quote(text: String) = text
                fun first() = quote("a")
            }
            class Beta<String> {
                fun quote(text: String) = text
                fun first() = quote("b")
            }
            private fun quote(text: kotlin.String) = text
            """,
        )

        assertEquals(emptyList(), findings)
    }

    @Test
    fun `imports that can change a literal type name leave member binding unknown`() {
        val imports = listOf("import sample.String", "import sample.Text as String", "import sample.*")

        imports.forEach { directive ->
            val findings = findingsIn(
                """
                $directive
                class Alpha {
                    fun quote(text: String) = text
                    fun first() = quote("a")
                }
                class Beta {
                    fun quote(text: String) = text
                    fun first() = quote("b")
                }
                private fun quote(text: kotlin.String) = text
                """,
            )

            assertEquals(emptyList(), findings, directive)
        }
    }

    @Test
    fun `contextual and annotated function types leave lambda binding unknown`() {
        val types = listOf("context(String) () -> Unit", "@ExtensionFunctionType (String) -> Unit")

        types.forEach { type ->
            val findings = findingsForMemberCall(
                member = "fun quote(action: $type) = action",
                call = "quote { println(it) }",
                helper = "fun quote(action: (String) -> Unit) = action",
            )

            assertEquals(emptyList(), findings, type)
        }
    }
}
