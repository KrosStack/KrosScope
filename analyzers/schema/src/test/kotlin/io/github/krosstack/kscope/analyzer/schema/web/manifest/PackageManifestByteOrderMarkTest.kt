package io.github.krosstack.kscope.analyzer.schema.web.manifest

import io.github.krosstack.kscope.analyzer.schema.TextIndex
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class PackageManifestByteOrderMarkTest {
    @Test
    fun `a marked package manifest retains the name span in the stored text`() {
        val text = "\uFEFF{\"name\":\"lib\"}"

        val name = requireNotNull(PackageManifestReader.read(text)?.name)

        assertEquals("lib", name.text)
        assertEquals(10, name.span.start)
        assertEquals(13, name.span.end)
        assertEquals(TextRange(1, 11, 1, 14), TextIndex(text).range(name.span))
    }
}
