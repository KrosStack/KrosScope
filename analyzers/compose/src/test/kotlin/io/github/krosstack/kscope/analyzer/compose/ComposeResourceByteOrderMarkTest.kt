package io.github.krosstack.kscope.analyzer.compose

import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class ComposeResourceByteOrderMarkTest {
    @Test
    fun `a marked xml declaration retains first and later line resource positions`() {
        val text = "\uFEFF<?xml version=\"1.0\"?><resources><string name=\"a\">x</string>\n" +
            "<string name=\"b\">y</string></resources>"
        val location = ComposeResourceLocation(ResourceFolder.VALUES, "values", null, "strings")

        val parsed = ComposeResourceReader().read(location, text.toByteArray(), lineCount = 2)

        assertEquals(null, parsed.problem)
        assertEquals(listOf("a", "b"), parsed.definitions.map { it.key.name })
        assertEquals(listOf(TextRange(1, 34, 1, 61), TextRange(2, 1, 2, 28)), parsed.definitions.map { it.declaration })
        assertEquals(listOf(TextRange(1, 48, 1, 49), TextRange(2, 15, 2, 16)), parsed.definitions.map { it.nameRange })
    }
}
