package io.github.krosstack.kscope.analyzer.schema.proto

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun proto(name: String) =
    "syntax = \"proto3\";\npackage p.$name;\nmessage ${name.uppercase()} { string x = 1; }\n"

class WireVirtualPathsTest {
    @Test
    fun `proto files whose paths differ only where a slash and an underscore meet get stubs of their own`() {
        val workspace = TestWorkspace(
            mapOf("lib/src/main/proto/a_b.proto" to proto("one"), "lib/src/main/proto/a/b.proto" to proto("two")),
            listOf(ModuleSpec(":lib", attributes = mapOf("wire.kotlin" to "true"))),
        )

        val sources = workspace.synthesize(WireKotlinSynthesizer()).second
        val paths = sources.map { it.virtualPath }

        assertEquals(sources.size, paths.distinct().size, paths.toString())
        assertTrue(sources.any { "class ONE" in it.text })
        assertTrue(sources.any { "class TWO" in it.text })
    }
}
