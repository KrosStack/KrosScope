package io.github.krosstack.kscope.analyzer.android.resources

import io.github.krosstack.kscope.analyzer.android.ResourceLocation
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ResourceReadingTest {
    private val reader = ResourceFileReader()
    private val values = ResourceLocation("values", null, "values", isXml = true, isKnownType = true)
    private val layout = ResourceLocation("layout", null, "main", isXml = true, isKnownType = true)

    @Test
    fun `a text resource without a final newline ends at the end of its last line`() {
        val location = ResourceLocation("raw", null, "config", isXml = false, isKnownType = true)
        val definition = reader.read(location, "{}".toByteArray()).definitions.single()
        assertEquals(TextRange(1, 1, 1, 3), definition.declaration)
    }

    @Test
    fun `a style item names the attribute it sets`() {
        val text = "<resources>\n<attr name=\"accent\" format=\"color\"/>\n<style name=\"T\">\n" +
            "<item name=\"accent\">#ff0000</item>\n<item name=\"android:textColor\">#000000</item>\n</style>\n</resources>"
        val uses = reader.read(values, text.toByteArray()).uses
        val attributeUse = uses.single { it.target == ResourceKey("attr", "accent") }
        assertEquals(ResourceKey("style", "T"), attributeUse.owner)
        assertEquals(TextRange(4, 13, 4, 19), attributeUse.range)
        assertEquals(listOf(ResourceKey("attr", "accent")), uses.map { it.target })
    }

    @Test
    fun `the range of an escaped reference covers its source spelling`() {
        val text = "<View xmlns:android=\"http://schemas.android.com/apk/res/android\" android:id=\"@+id/&#x74;itle\"/>"
        val definition = reader.read(layout, text.toByteArray()).definitions
            .single { it.key == ResourceKey("id", "title") }
        val start = text.indexOf("&#x74;itle") + 1
        assertNotNull(definition)
        assertEquals(TextRange(1, start, 1, start + "&#x74;itle".length), definition.nameRange)
    }
}
