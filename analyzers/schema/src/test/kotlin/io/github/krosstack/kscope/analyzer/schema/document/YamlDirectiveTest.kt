package io.github.krosstack.kscope.analyzer.schema.document

import kotlin.test.Test
import kotlin.test.assertEquals

class YamlDirectiveTest {
    @Test
    fun `a directive after leading comments and blank lines is still a directive`() {
        val text = "# generated\n\n%YAML 1.2\n---\nopenapi: 3.0.3\npaths: {}\n"

        assertEquals(listOf("openapi", "paths"), readDocument(text).keys())
    }
}
