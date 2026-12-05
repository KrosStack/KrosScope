package io.github.krosstack.kscope.detekt

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleBehavingTypeLiteralBindingTest {
    @Test
    fun `binding accepts matching literal types`() {
        val cases = listOf(
            "String" to "\"a\"",
            "Boolean" to "true",
            "Char" to "'a'",
            "Byte" to "127",
            "Short" to "32767",
            "Int" to "2_147_483_647",
            "Long" to "9223372036854775807L",
            "UByte" to "255u",
            "UShort" to "65535u",
            "UInt" to "4294967295u",
            "ULong" to "18446744073709551615uL",
            "Float" to "1.0f",
            "Double" to "1.0",
            "Int" to "0b101",
            "Int" to "0x0b",
        )

        cases.forEach { (type, literal) ->
            val findings = findingsForMemberCall(
                member = "fun quote(value: $type) = value",
                call = "quote($literal)",
                helper = "fun quote(value: $type) = value",
            )

            assertEquals(1, findings.size, "$type: $literal")
        }
    }

    @Test
    fun `binding rejects numeric literals outside the declared type`() {
        val cases = listOf(
            "Byte" to "128",
            "Short" to "32768",
            "Int" to "2147483648",
            "Long" to "9223372036854775808",
            "UByte" to "256u",
            "UShort" to "65536u",
            "UInt" to "4294967296u",
            "Int" to "1L",
            "Int" to "1u",
            "UInt" to "1",
            "Float" to "1.0",
            "Double" to "1.0f",
            "Double" to "1",
        )

        cases.forEach { (type, literal) ->
            val findings = findingsForMemberCall(
                member = "fun quote(value: $type) = value",
                call = "quote($literal)",
                helper = "fun quote(value: Any) = value",
            )

            assertEquals(emptyList(), findings, "$type: $literal")
        }
    }

    @Test
    fun `a null literal binds only to a nullable parameter`() {
        val cases = listOf("Int" to 0, "Int?" to 1)

        cases.forEach { (type, expected) ->
            val findings = findingsForMemberCall(
                member = "fun quote(value: $type) = value",
                call = "quote(null)",
                helper = "fun quote(value: Any?) = value",
            )

            assertEquals(expected, findings.size, type)
        }
    }
}
