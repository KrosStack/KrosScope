package io.github.krosstack.kscope.analyzer.compose

import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ComposeResourceReaderTest {
    @Test
    fun `zero line drawables and fonts retain a minimal declaration range`() {
        val cases = listOf(ResourceFolder.DRAWABLE to ResourceType.DRAWABLE, ResourceFolder.FONT to ResourceType.FONT)
        for ((folder, type) in cases) {
            val location = ComposeResourceLocation(folder, folder.name.lowercase(), null, "asset")

            val definition = ComposeResourceReader().read(location, byteArrayOf(0, 10), lineCount = 0)
                .definitions.single()

            assertEquals(ResourceKey(type, "asset"), definition.key)
            assertEquals(TextRange(1, 1, 2, 1), definition.declaration)
            assertEquals(TextRange(1, 1, 1, 1), definition.nameRange)
        }
    }

    @Test
    fun `a drawable without a trailing newline ends at the end of its last line`() {
        val location = ComposeResourceLocation(ResourceFolder.DRAWABLE, "drawable", null, "icon")

        val definition = ComposeResourceReader().read(location, "<vector/>".toByteArray(), lineCount = 1)
            .definitions.single()

        assertEquals(TextRange(1, 1, 1, 10), definition.declaration)
    }

    @Test
    fun `a values file with a byte order mark reports columns of the original text`() {
        val text = "﻿<resources><string name=\"a\">x</string></resources>"
        val location = ComposeResourceLocation(ResourceFolder.VALUES, "values", null, "strings")

        val definition = ComposeResourceReader().read(location, text.toByteArray(), lineCount = 1)
            .definitions.single()

        val start = text.indexOf("<string") + 1
        val end = text.indexOf("</string>") + "</string>".length + 1
        assertEquals(TextRange(1, start, 1, end), definition.declaration)
        assertEquals(text.indexOf("\"a\"") + 2, definition.nameRange.startColumn)
    }

    @Test
    fun `a values file with an unsupported xml declaration is reported as a problem`() {
        val location = ComposeResourceLocation(ResourceFolder.VALUES, "values", null, "strings")
        val text = "<?xml version=\"2.0\"?><resources/>"

        val parsed = ComposeResourceReader().read(location, text.toByteArray(), lineCount = 1)

        assertNotNull(parsed.problem)
    }

    @Test
    fun `empty drawables and fonts end at the start of the file`() {
        for (folder in listOf(ResourceFolder.DRAWABLE, ResourceFolder.FONT)) {
            val location = ComposeResourceLocation(folder, folder.name.lowercase(), null, "asset")

            val definition = ComposeResourceReader().read(location, byteArrayOf(), lineCount = 0)
                .definitions.single()

            assertEquals(TextRange(1, 1, 1, 1), definition.declaration)
            assertEquals(TextRange(1, 1, 1, 1), definition.nameRange)
        }
    }
}
