package io.github.krosstack.kscope.analyzer.android.manifest

import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class ManifestByteOrderMarkTest {
    @Test
    fun `a manifest retains component name class and resource positions after a byte order mark`() {
        val text = "\uFEFF<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
            "<application android:name=\".App\" android:label=\"@string/a\"/></manifest>"

        val parsed = ManifestReader().read(text.toByteArray())

        assertEquals(null, parsed.problem)
        val application = parsed.components.single()
        assertEquals(".App", application.written)
        assertEquals(TextRange(1, 71, 1, 131), application.declaration)
        assertEquals(TextRange(1, 98, 1, 102), application.nameRange)
        assertEquals(TextRange(1, 98, 1, 102), application.classMention?.range)
        assertEquals(TextRange(1, 119, 1, 128), application.uses.resources.single().range)
    }
}
