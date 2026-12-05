package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TABLE = "CREATE TABLE item (id INTEGER NOT NULL);\n"

class SqlDelightVirtualPathsTest {
    @Test
    fun `files whose paths differ only where a slash and an underscore meet get stubs of their own`() {
        val workspace = TestWorkspace(
            mapOf(
                "data/db/src/main/sqldelight/com/a_b/C.sq" to TABLE,
                "data/db/src/main/sqldelight/com/a/b_C.sq" to TABLE,
            ),
            listOf(ModuleSpec(":data:db", attributes = mapOf("sqldelight.database.Db.package" to "com.example"))),
        )

        val sources = workspace.synthesize(SqlDelightSynthesizer()).second
        val paths = sources.map { it.virtualPath }

        assertEquals(sources.size, paths.distinct().size, paths.toString())
        assertTrue(sources.any { "package com.a_b" in it.text })
        assertTrue(sources.any { "package com.a\n" in it.text })
    }
}
