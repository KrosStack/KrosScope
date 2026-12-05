package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.link.TreeTestCodeFixture
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AffectsPlacementTest {
    @Test
    fun `cross repository groups retain repository and mixed test flagged files remain production`() {
        val map = TreeTestCodeFixture().map(setOf("normal", "check"))
        val source = "f:other//targets/one/main/Users.kt"
        val selection = assertNotNull(AffectsSelection.of(map.explorer, source, null))
        val symbols = map.explorer.declarations.all.filter { it.branch?.id == "f:repo//clients/app/main/Users.kt" }
        val entries = symbols.map {
            ImpactEntry(NodeRef.OfSymbol(it.symbol.id), 1, "exact", emptyList())
        }
        val result = AffectsFixture().result(entries)
        val answer = assertNotNull(AffectsAnswer(map.explorer, selection).of(result))

        assertEquals(":clients:app", answer.groups.single().module)
        assertEquals("repo", answer.groups.single().repository)
        assertEquals(listOf("2 declarations"), answer.groups.single().rows.single().counts)
        assertEquals(emptyList(), answer.tests)
        assertNotNull(map.explorerSelection(answer.groups.single().rows.single().node))
    }

    @Test
    fun `generated symbols placed at their source of truth keep its selectable file`() {
        val fixture = ExplorerFixture()
        val subject = fixture.symbol("subject")
        val source = checkNotNull(subject.declaration).artifact
        val generated = fixture.symbol("generated").copy(
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", NodeRef.OfArtifact(source)),
        )
        val map = fixture.map(subject, generated)
        val selection = assertNotNull(AffectsSelection.of(map.explorer, fixture.fileId, subject.id.value))
        val entry = ImpactEntry(NodeRef.OfSymbol(generated.id), 1, "exact", emptyList())
        val answer = assertNotNull(AffectsAnswer(map.explorer, selection).of(AffectsFixture().result(listOf(entry))))

        assertEquals(fixture.fileId, answer.groups.single().rows.single().node)
        assertEquals(listOf("1 declaration"), answer.groups.single().rows.single().counts)
        assertNotNull(map.explorerSelection(fixture.fileId, generated.id.value))
    }
}
