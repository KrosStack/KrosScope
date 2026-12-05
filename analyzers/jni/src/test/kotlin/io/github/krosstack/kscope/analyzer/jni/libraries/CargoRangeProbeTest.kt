package io.github.krosstack.kscope.analyzer.jni.libraries

import io.github.krosstack.kscope.analyzer.jni.NativeWorkspace
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class CargoRangeProbeTest {
    @Test
    fun `supplementary characters before an inline cargo name preserve its UTF16 range`() {
        val text = "lib = { other = \"\uD83D\uDE00\", name = \"checksum\", crate-type = [\"cdylib\"] }"
        val symbol = NativeWorkspace(mapOf("bridge/Cargo.toml" to text)).symbols(LibraryTargetProducer()).single()
        assertEquals("checksum", symbol.name)
        assertEquals(TextRange(1, 31, 1, 39), symbol.nameLocation?.range)
        assertEquals(TextRange(1, 31, 1, 39), symbol.declaration?.range)
    }

    @Test
    fun `escaped cargo names publish the complete source spelling range`() {
        val text = "[lib]\nname = \"check\\u0073um\"\ncrate-type = [\"cdylib\"]\n"
        val symbol = NativeWorkspace(mapOf("bridge/Cargo.toml" to text)).symbols(LibraryTargetProducer()).single()
        assertEquals("checksum", symbol.name)
        assertEquals(TextRange(2, 9, 2, 22), symbol.nameLocation?.range)
        assertEquals(TextRange(2, 9, 2, 22), symbol.declaration?.range)
    }

    @Test
    fun `an inline cargo table locates the selected name rather than an earlier equal value`() {
        val text = "package = { name = \"checksum\" }\nlib = { name = \"check\\u0073um\", crate-type = [\"cdylib\"] }"
        val target = CargoLibraryReader().read(text).single()
        assertEquals("checksum", target.name)
        assertEquals(TextRange(2, 17, 2, 30), target.nameRange)
    }
}
