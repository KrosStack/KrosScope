package io.github.krosstack.kscope.analyzer.android.resources

import io.github.krosstack.kscope.analyzer.android.ResourceLocation
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class XmlTextRangeProbeTest {
    @Test
    fun `an alias range covers the raw numeric entity spelling`() {
        val text = "<resources><item type=\"string\" name=\"alias\">&#64;string/target</item></resources>"
        val location = ResourceLocation("values", null, "strings", isXml = true, isKnownType = true)
        val parsed = ResourceFileReader().read(location, text.toByteArray())
        assertEquals(null, parsed.problem)
        assertEquals(ResourceKey("string", "target"), parsed.uses.single().target)
        assertEquals(TextRange(1, 45, 1, 63), parsed.uses.single().range)
    }

    @Test
    fun `escaped leading whitespace stays outside an escaped alias range`() {
        val text = "<resources><item type=\"string\" name=\"alias\">&#32;&#64;string/target&#32;</item></resources>"
        val location = ResourceLocation("values", null, "strings", isXml = true, isKnownType = true)
        val parsed = ResourceFileReader().read(location, text.toByteArray())
        assertEquals(null, parsed.problem)
        assertEquals(TextRange(1, 50, 1, 68), parsed.uses.single().range)
    }

    @Test
    fun `a cdata alias range covers its literal text`() {
        val text = "<resources><item type=\"string\" name=\"alias\"><![CDATA[@string/target]]></item></resources>"
        val location = ResourceLocation("values", null, "strings", isXml = true, isKnownType = true)
        val parsed = ResourceFileReader().read(location, text.toByteArray())
        assertEquals(null, parsed.problem)
        assertEquals(TextRange(1, 54, 1, 68), parsed.uses.single().range)
    }

    @Test
    fun `normalized newlines before an escaped alias keep raw line positions`() {
        val text = "<resources><item type=\"string\" name=\"alias\">\r\n &#64;string/target\r\n</item></resources>"
        val location = ResourceLocation("values", null, "strings", isXml = true, isKnownType = true)
        val parsed = ResourceFileReader().read(location, text.toByteArray())
        assertEquals(null, parsed.problem)
        assertEquals(TextRange(2, 2, 2, 20), parsed.uses.single().range)
    }
}
