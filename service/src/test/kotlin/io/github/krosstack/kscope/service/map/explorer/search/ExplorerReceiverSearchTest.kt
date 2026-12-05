package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.ProducerSymbols
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerReceiverSearchTest {
    private val fixture = ExplorerFixture()
    private val accessor = ProducerSymbols(fixture).resources.single { it.name == "priority_low" }

    @Test
    fun `generated resource receivers distinguish search labels without losing either hit`() {
        val drawable = accessor.copy(
            id = SymbolId(accessor.id.value.replace("this:string", "this:drawable")),
            signature = "public val Res.drawable.priority_low: DrawableResource",
        )
        val map = fixture.map(accessor, drawable)
        val hits = map.explorerSearch("priority_low").groups.single().hits
        assertEquals(setOf("Res.string.priority_low", "Res.drawable.priority_low"), hits.map { it.label }.toSet())
        assertEquals(setOf(accessor.id.value, drawable.id.value), hits.map { it.symbol }.toSet())
        hits.forEach { hit ->
            val selection = checkNotNull(map.explorerSelection(hit.node, hit.symbol))
            assertEquals(hit.label, selection.subject.title)
        }
    }

    @Test
    fun `receiver names appear in members and selection headers`() {
        val source = accessor.copy(declaration = fixture.symbol("priority_low").declaration)
        val map = fixture.map(source)
        val file = checkNotNull(map.explorerSelection(fixture.fileId))
        assertEquals("Res.string.priority_low", file.members.orEmpty().single().name)
        assertEquals(
            "Res.string.priority_low",
            checkNotNull(map.explorerSelection(fixture.fileId, source.id.value)).subject.title,
        )
    }

    @Test
    fun `generated hits with the same package and label add the symbol kind`() {
        val generated = fixture.symbol("same").copy(
            declaration = null,
            origin = SymbolOrigin.Generated("generator", null),
        )
        val other = generated.copy(
            id = SymbolId(generated.id.value.replace("same()", "Other#same()")),
            kind = SymbolKind("java.method", SymbolCategory.CALLABLE),
        )
        val hits = fixture.map(generated, other).explorerSearch("same").groups.single().hits
        assertEquals(2, hits.size)
        assertEquals(2, hits.map { listOf(it.label, it.what, it.where) }.toSet().size)
        assertEquals(
            setOf(":app, sample, generated, kotlin.function", ":app, sample, generated, java.method"),
            hits.map { it.where }.toSet(),
        )
    }

    @Test
    fun `kind fallback adds no second copy of an already displayed package`() {
        val source = fixture.symbol("same").copy(
            declaration = null,
            origin = SymbolOrigin.Generated("generator", null),
        )
        val other = source.copy(
            id = SymbolId(source.id.value.replace("same()", "Other#same()")),
            kind = SymbolKind("java.method", SymbolCategory.CALLABLE),
        )
        val third = source.copy(id = SymbolId(source.id.value.replace("sample/", "another/")))
        val hits = fixture.map(source, other, third).explorerSearch("same").groups.single().hits
        assertEquals(3, hits.size)
        assertEquals(
            setOf(
                ":app, sample, generated, kotlin.function",
                ":app, sample, generated, java.method",
                ":app, another, generated",
            ),
            hits.map { it.where }.toSet(),
        )
    }
}
