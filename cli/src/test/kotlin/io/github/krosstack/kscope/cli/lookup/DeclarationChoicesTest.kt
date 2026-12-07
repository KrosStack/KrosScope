package io.github.krosstack.kscope.cli.lookup

import io.github.krosstack.kscope.service.NodeResolution
import io.github.krosstack.kscope.service.WorkspacePathException
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class DeclarationChoicesTest {
    private val unchanged: (String) -> String = { it }

    @Test
    fun `a declaration without a location keeps its id`() {
        val value = declarationValue("chosen", emptyList(), unchanged) { error("There is no location to resolve") }
        assertEquals("chosen", value)
    }

    @Test
    fun `a location that resolves to another declaration keeps the id`() {
        val value = declarationValue("chosen", listOf("Source.kt:3"), unchanged) {
            NodeResolution(it, listOf("nested"))
        }
        assertEquals("chosen", value)
    }

    @Test
    fun `a location that remains ambiguous keeps the id`() {
        val value = declarationValue("chosen", listOf("Source.kt:3"), unchanged) {
            NodeResolution(it, listOf("chosen", "other"))
        }
        assertEquals("chosen", value)
    }

    @Test
    fun `a path that needs a repository directory keeps the id`() {
        val value = declarationValue("chosen", listOf("Source.kt:3"), unchanged) {
            throw WorkspacePathException("Name the directory")
        }
        assertEquals("chosen", value)
    }

    @Test
    fun `a location is printed exactly as resolved only for its one declaration`() {
        val value = declarationValue("chosen", listOf("src/Source.kt:3"), unchanged) {
            assertEquals("src/Source.kt:3", it)
            NodeResolution(it, listOf("chosen"))
        }
        assertEquals("src/Source.kt:3", value)
    }

    @Test
    fun `a location is checked as the command converts it from the folder the user is in`() {
        val converted = mapOf("lib/A.kt:3" to "app/lib/A.kt:3", "../lib/A.kt:3" to "lib/A.kt:3")
        val value = declarationValue("chosen", converted.keys.toList(), { converted.getValue(it) }) {
            NodeResolution(it, if (it == "lib/A.kt:3") listOf("chosen") else listOf("nested"))
        }
        assertEquals("../lib/A.kt:3", value)
    }

    @Test
    fun `no form that selects the declaration from the folder keeps the id`() {
        val value = declarationValue("chosen", listOf("lib/A.kt:3"), { "app/$it" }) {
            NodeResolution(it, listOf("nested"))
        }
        assertEquals("chosen", value)
    }

    @Test
    fun `a location that the parser would read as an argument file or an option keeps the id`() {
        listOf("@lib/A.kt:3", "-lib/A.kt:3").forEach { typed ->
            val value = declarationValue("chosen", listOf(typed), unchanged) { NodeResolution(it, listOf("chosen")) }
            assertEquals("chosen", value, typed)
        }
    }

    @Test
    fun `the next form is printed when the first one would be changed by the parser`() {
        val value = declarationValue("chosen", listOf("@lib/A.kt:3", "./@lib/A.kt:3"), unchanged) {
            NodeResolution(it, listOf("chosen"))
        }
        assertEquals("./@lib/A.kt:3", value)
    }
}
