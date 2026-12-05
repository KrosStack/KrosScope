package io.github.krosstack.kscope.analyzer.android.resources

import io.github.krosstack.kscope.analyzer.android.ResourceLocation
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class ResourceFileReaderTest {
    @Test
    fun `zero line file resources retain a minimal declaration range`() {
        for (type in listOf("drawable", "font", "raw", "mipmap")) {
            val location = ResourceLocation(type, null, "asset", isXml = false, isKnownType = true)

            val definition = ResourceFileReader().read(location, byteArrayOf(0, 10))
                .definitions.single()

            assertEquals(ResourceKey(type, "asset"), definition.key)
            assertEquals(TextRange(1, 1, 2, 1), definition.declaration)
            assertEquals(TextRange(1, 1, 1, 1), definition.nameRange)
        }
    }

    @Test
    fun `binary file resources end where their content ends`() {
        val location = ResourceLocation("drawable", null, "icon", isXml = false, isKnownType = true)
        val expected = mapOf(
            byteArrayOf(0, 10, 65, 10) to TextRange(1, 1, 3, 1),
            byteArrayOf(0, 10, 65) to TextRange(1, 1, 2, 2),
            byteArrayOf() to TextRange(1, 1, 1, 1),
        )

        for ((content, range) in expected) {
            assertEquals(range, ResourceFileReader().read(location, content).definitions.single().declaration)
        }
    }
}
