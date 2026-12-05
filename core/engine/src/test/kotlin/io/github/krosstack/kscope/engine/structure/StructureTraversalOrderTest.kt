package io.github.krosstack.kscope.engine.structure

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StructureTraversalOrderTest {
    @Test
    fun `a directory limit keeps the entries that come first in name order`() = StructureWorkspace().use { workspace ->
        workspace.file("alpha/Cargo.toml")
        workspace.file("Zeta/package.json")

        val found = StructureScanner(StructureScanner.DEFAULT_DEPTH, maxDirectories = 2).scan(workspace.root)

        assertTrue(found.truncated)
        assertEquals(listOf("Zeta"), found.projects.map { it.directory })
    }
}
