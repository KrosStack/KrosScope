package io.github.krosstack.kscope.analyzer.android.xml

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class XmlReaderTest {
    @Test
    fun `a malformed declaration is an error of the document and not an exception`() {
        val document = XmlReader().parse("<?xml version=\"9.9\"?><a/>")
        assertNotNull(document.error)
    }

    @Test
    fun `a well formed document has no error`() {
        assertNull(XmlReader().parse("<?xml version=\"1.0\"?><a/>").error)
    }
}
