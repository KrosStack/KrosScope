package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.analyzer.schema.FakeGraph
import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestRepository
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import kotlin.test.Test
import kotlin.test.assertEquals

private fun entitySymbol(name: String): Symbol = Samples.symbol.copy(
    id = SymbolIdentity.workspace(
        TestRepository.moduleId(":data"),
        "main",
        SymbolDescriptor().namespace("p").type(name),
    ).toSymbolId(),
    kind = SymbolKind("kotlin.class", SymbolCategory.TYPE),
    name = name,
    qualifiedName = "p.$name",
    signature = name,
    container = null,
    flags = emptySet(),
    scope = Scope(),
    attributes = mapOf("annotations" to "androidx.room.Entity"),
)

private fun propertySymbol(owner: Symbol): Symbol = owner.copy(
    id = SymbolIdentity.workspace(
        TestRepository.moduleId(":data"),
        "main",
        SymbolDescriptor().namespace("p").type(owner.name).term("value"),
    ).toSymbolId(),
    kind = SymbolKind("kotlin.property", SymbolCategory.VARIABLE),
    name = "value",
    qualifiedName = "${owner.qualifiedName}.value",
    signature = "value",
    container = owner.id,
    attributes = mapOf("annotations" to "androidx.room.ColumnInfo", "annotation.ColumnInfo.name" to "value"),
)

class RoomMemberReadsTest {
    private val entities = listOf("Note", "Task", "Tag").map(::entitySymbol)
    private val symbols = entities + entities.map(::propertySymbol)

    @Test
    fun `entities without exported schemas need no member reads for argument diagnostics`() {
        assertEquals(listOf(0, 0, 0), memberReads())
    }

    @Test
    fun `argument diagnostics reuse the members read for schema bindings`() {
        assertEquals(listOf(1, 1, 1), memberReads(schemaFacts(), expectedBindings = 3))
    }

    private fun schemaFacts(): List<Fact> {
        val tables = entities.joinToString(",") {
            """{"tableName":"${it.name}","createSql":"","fields":[""" +
                """{"fieldPath":"value","columnName":"value","affinity":"TEXT","notNull":true}]}"""
        }
        val json = """{"formatVersion":1,"database":{"version":1,"entities":[$tables]}}"""
        val workspace = TestWorkspace(
            mapOf("data/schemas/p.Database/1.json" to json),
            listOf(ModuleSpec(":data")),
        )
        return workspace.produce(RoomSchemaProducer()).facts()
    }

    private fun memberReads(schema: List<Fact> = emptyList(), expectedBindings: Int = 0): List<Int> {
        val workspace = TestWorkspace(emptyMap(), listOf(ModuleSpec(":data")))
        val graph = FakeGraph(schema + symbols.map { Fact.OfSymbol(it) }, workspace.model)
        val reads = mutableListOf<SymbolId>()
        val reader = object : GraphReader by graph {
            override fun symbols(query: SymbolQuery): List<Symbol> {
                query.container?.let { reads += it }
                return graph.symbols(query)
            }
        }
        val out = mutableListOf<Fact>()

        RoomLinker().link(reader) { out += it.facts }

        assertEquals(emptyList(), out.filterIsInstance<Fact.OfDiagnostic>())
        assertEquals(expectedBindings, out.relationships().count { it.subKind == "schema-entity" })
        assertEquals(expectedBindings, out.relationships().count { it.subKind == "schema-field" })
        return entities.map { entity -> reads.count { it == entity.id } }
    }
}
