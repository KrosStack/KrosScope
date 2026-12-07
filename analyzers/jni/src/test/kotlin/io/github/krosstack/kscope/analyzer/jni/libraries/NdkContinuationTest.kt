package io.github.krosstack.kscope.analyzer.jni.libraries

import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class NdkContinuationTest {
    @Test
    fun `a name after a line continuation is located in the physical line`() {
        val text = "include \$(CLEAR_VARS)\nLOCAL_MODULE := \\\n    checksum\ninclude \$(BUILD_SHARED_LIBRARY)\n"
        assertEquals(TextRange(3, 5, 3, 13), NdkLibraryReader().read(text).single().nameRange)
    }
}
