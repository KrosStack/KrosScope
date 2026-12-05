package io.github.krosstack.kscope.analyzer.android.resources

import io.github.krosstack.kscope.analyzer.android.ResourceLocation
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class ResourceByteOrderMarkTest {
    @Test
    fun `values retain declaration name and reference positions after a byte order mark`() {
        val text = "\uFEFF<resources><string name=\"a\">@string/b</string></resources>"
        val location = ResourceLocation("values", null, "strings", isXml = true, isKnownType = true)

        val parsed = ResourceFileReader().read(location, text.toByteArray())

        assertEquals(null, parsed.problem)
        val definition = parsed.definitions.single()
        assertEquals(ResourceKey("string", "a"), definition.key)
        assertEquals(TextRange(1, 13, 1, 48), definition.declaration)
        assertEquals(TextRange(1, 27, 1, 28), definition.nameRange)
        assertEquals(TextRange(1, 30, 1, 39), parsed.uses.single().range)
    }

    @Test
    fun `layouts retain file id reference and class positions after a byte order mark`() {
        val text = "\uFEFF<p.View xmlns:android=\"http://schemas.android.com/apk/res/android\" " +
            "android:id=\"@+id/a\" android:text=\"@string/b\"/>"
        val location = ResourceLocation("layout", null, "screen", isXml = true, isKnownType = true)

        val parsed = ResourceFileReader().read(location, text.toByteArray())

        assertEquals(null, parsed.problem)
        assertEquals(listOf(ResourceKey("layout", "screen"), ResourceKey("id", "a")), parsed.definitions.map { it.key })
        assertEquals(
            listOf(TextRange(1, 1, 1, 115), TextRange(1, 2, 1, 115)),
            parsed.definitions.map { it.declaration },
        )
        assertEquals(listOf(TextRange(1, 1, 1, 1), TextRange(1, 86, 1, 87)), parsed.definitions.map { it.nameRange })
        assertEquals(TextRange(1, 103, 1, 112), parsed.uses.single().range)
        assertEquals(TextRange(1, 3, 1, 9), parsed.classMentions.single().range)
    }

    @Test
    fun `a marked xml declaration leaves subsequent line positions unchanged`() {
        val text = "\uFEFF<?xml version=\"1.0\"?>\r\n<resources>\r\n" +
            "<string name=\"a\">@string/b</string>\r\n</resources>"
        val location = ResourceLocation("values", null, "strings", isXml = true, isKnownType = true)

        val parsed = ResourceFileReader().read(location, text.toByteArray())

        assertEquals(null, parsed.problem)
        assertEquals(TextRange(3, 1, 3, 36), parsed.definitions.single().declaration)
        assertEquals(TextRange(3, 15, 3, 16), parsed.definitions.single().nameRange)
        assertEquals(TextRange(3, 18, 3, 27), parsed.uses.single().range)
    }
}
