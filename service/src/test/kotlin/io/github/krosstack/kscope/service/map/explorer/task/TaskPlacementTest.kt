package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.retrieval.FileRole
import io.github.krosstack.kscope.retrieval.RankedFile
import io.github.krosstack.kscope.retrieval.RankedSymbol
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.link.TreeTestCodeFixture
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class TaskPlacementTest {
    @Test
    fun `ranked cross repository files retain repository labels and complete selectable identities`() {
        val map = TreeTestCodeFixture().map(setOf("normal", "check"))
        val symbols = map.explorer.declarations.all.map { it.symbol }
        val files = symbols.map { checkNotNull(it.declaration).artifact }.distinct().reversed()
        val ranked = files.map { RankedFile(it, 1.0, FileRole.READ, emptyList()) }
        val result = taskResult(ranked).copy(symbols = symbols.map { RankedSymbol(it, 1.0) })
        val answer = TaskAnswer(map.explorer).of(result)

        assertEquals(listOf(":targets:one", ":clients:app"), answer.groups.map { it.module })
        assertEquals(listOf("Other", "repo"), answer.groups.map { it.repository })
        assertEquals(emptyList(), answer.tests)
        answer.groups.flatMap { it.rows }.forEach { row ->
            assertNotNull(map.explorerSelection(row.node))
            row.declarations.forEach { assertNotNull(map.explorerSelection(it.node, it.symbol)) }
        }
    }

    @Test
    fun `ranked generated declarations at a source file remain selectable in that file`() {
        val fixture = ExplorerFixture()
        val source = fixture.symbol("source")
        val artifact = checkNotNull(source.declaration).artifact
        val generated = fixture.symbol("generated").copy(
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", NodeRef.OfArtifact(artifact)),
        )
        val map = fixture.map(source, generated)
        val files = listOf(RankedFile(artifact, 1.0, FileRole.READ, emptyList()))
        val result = taskResult(files).copy(symbols = listOf(RankedSymbol(generated, 1.0)))
        val declaration = TaskAnswer(map.explorer).of(result).groups.single().rows.single().declarations.single()

        assertEquals(fixture.fileId, declaration.node)
        assertEquals(generated.id.value, declaration.symbol)
        assertEquals("generated", declaration.name)
        assertNotNull(map.explorerSelection(declaration.node, declaration.symbol))
    }
}
