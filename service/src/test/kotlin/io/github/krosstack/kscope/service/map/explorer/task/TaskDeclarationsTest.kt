package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.retrieval.RankedSymbol
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class TaskDeclarationsTest {
    @Test
    fun `ranked declaration titles use all file peers including unranked overloads`() {
        val fixture = ExplorerFixture()
        val function = fixture.symbol("read").copy(signature = "fun read(value: String): Unit")
        val first = function.copy(id = SymbolId(function.id.value.replace("read()", "read(kotlin.String)")))
        val second = function.copy(id = SymbolId(function.id.value.replace("read()", "read(kotlin.Int)")))
        val map = fixture.map(first, second)
        val result = taskResult(listOf(TaskFixture().file(first))).copy(symbols = listOf(RankedSymbol(first, 1.0)))
        val declaration = TaskAnswer(map.explorer).of(result).groups.single().rows.single().declarations.single()

        assertEquals("read(String)", declaration.name)
        assertEquals(
            assertNotNull(map.explorerSelection(fixture.fileId, first.id.value)).subject.title,
            declaration.name,
        )
    }

    @Test
    fun `files now show six ranked declarations with roles and moreDeclarations while all shows every one`() {
        val world = RelationsWorld()
        val owner = world.symbol(":one", "Holder", "kotlin.class")
        val property = world.symbol(":one", "value", "kotlin.property", owner)
        val methods = (1..7).map { world.symbol(":one", "run$it", owner = owner) }
        val ranked = listOf(property) + methods.reversed() + owner
        val fixture = TaskFixture()
        val result = taskResult(listOf(fixture.file(owner))).copy(symbols = ranked.map { RankedSymbol(it, 1.0) })
        val builder = TaskAnswer(world.map().explorer)
        val row = builder.of(result).groups.single().rows.single()
        val all = builder.of(result, RowLimit.ALL).groups.single().rows.single()

        assertEquals(listOf("value", "run7", "run6", "run5", "run4", "run3"), row.declarations.map { it.name })
        assertEquals(ranked.take(6).map { it.id.value }, row.declarations.map { it.symbol })
        assertEquals(
            listOf(Role.PROPERTY) + List(5) { Role.FUNCTION },
            row.declarations.map { it.role },
        )
        assertEquals("+3 more", row.moreDeclarations)
        assertEquals(ranked.map { it.id.value }, all.declarations.map { it.symbol })
        assertEquals(null, all.moreDeclarations)
        assertEquals(
            setOf("node", "name", "icon", "reasons", "declarations", "moreDeclarations"),
            Json.parseToJsonElement(MapJson.encode(row)).jsonObject.keys,
        )
        assertEquals(
            setOf("node", "name", "icon", "reasons", "declarations"),
            Json.parseToJsonElement(MapJson.encode(all)).jsonObject.keys,
        )
    }
}
