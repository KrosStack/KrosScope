package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.analyzer.schema.FakeGraph
import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestRepository
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import kotlin.test.Test
import kotlin.test.assertEquals

private val cutName = "a".repeat(500)

private fun roomType(name: String, annotation: String, attributes: Map<String, String> = emptyMap()): Symbol =
    Samples.symbol.copy(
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
        attributes = mapOf("annotations" to "androidx.room.$annotation") + attributes,
    )

private fun cutArgument(key: String): Map<String, String> =
    mapOf("annotation.$key" to cutName, "annotation.$key.truncated" to "true")

private fun roomProperty(owner: Symbol, name: String): Symbol =
    roomType(name, "ColumnInfo", cutArgument("ColumnInfo.name")).copy(
        id = SymbolIdentity.workspace(
            TestRepository.moduleId(":data"),
            "main",
            SymbolDescriptor().namespace("p").type(owner.name).term(name),
        ).toSymbolId(),
        kind = SymbolKind("kotlin.property", SymbolCategory.VARIABLE),
        container = owner.id,
    )

private fun exportedSymbols(table: String, column: String = "", path: String = ""): List<Symbol> {
    val fields = if (column.isEmpty()) {
        ""
    } else {
        """{"fieldPath":"$path","columnName":"$column","affinity":"TEXT","notNull":true}"""
    }
    val json = """{"formatVersion":1,"database":{"version":1,"entities":[""" +
        """{"tableName":"$table","createSql":"","fields":[$fields]}]}}"""
    val workspace = TestWorkspace(
        mapOf("data/schemas/p.DatabaseClass/1.json" to json),
        listOf(ModuleSpec(":data")),
    )
    return workspace.produce(RoomSchemaProducer()).facts().filterIsInstance<Fact.OfSymbol>().map { it.value }
}

private fun linkRoom(symbols: List<Symbol>, uses: List<Fact> = emptyList()): List<Fact> {
    val workspace = TestWorkspace(emptyMap(), listOf(ModuleSpec(":data")))
    val out = mutableListOf<Fact>()
    val facts = symbols.map { Fact.OfSymbol(it) } + uses
    RoomLinker().link(FakeGraph(facts, workspace.model)) { out += it.facts }
    return out
}

private fun assertCutNote(facts: List<Fact>, symbol: Symbol, key: String) {
    val note = facts.filterIsInstance<Fact.OfDiagnostic>().single().value
    assertEquals(DiagnosticSeverity.INFO, note.severity)
    assertEquals("room.argument-truncated", note.code.value)
    assertEquals("Room $key was truncated and was not analysed.", note.message)
    assertEquals(symbol.nameLocation ?: symbol.declaration, note.location)
}

class RoomTruncatedArgumentsTest {
    private val entity = roomType("EntityClass", "Entity", cutArgument("Entity.tableName"))
    private val database = roomType("DatabaseClass", "Database")
    private val schema = exportedSymbols(cutName).single()

    @Test
    fun `a cut table name cannot bind a schema table matching its prefix`() {
        val facts = linkRoom(listOf(entity, schema))

        assertEquals(emptyList(), facts.relationships())
        assertCutNote(facts, entity, "Entity.tableName")
    }

    @Test
    fun `a cut table name does not fall back to the class name`() {
        val renamed = roomType(cutName, "Entity", cutArgument("Entity.tableName"))

        val facts = linkRoom(listOf(renamed, schema))

        assertEquals(emptyList(), facts.relationships())
        assertCutNote(facts, renamed, "Entity.tableName")
    }

    @Test
    fun `a cut column name cannot bind a schema field matching its prefix`() {
        val completeEntity = entity.copy(attributes = mapOf("annotations" to "androidx.room.Entity"))
        val schemaSymbols = exportedSymbols(completeEntity.name, cutName, "other")

        for (name in listOf("value", cutName)) {
            val property = roomProperty(completeEntity, name)

            val facts = linkRoom(listOf(completeEntity, property) + schemaSymbols)

            assertEquals(listOf("schema-entity"), facts.relationships().map { it.subKind })
            assertCutNote(facts, property, "ColumnInfo.name")
        }
    }

    @Test
    fun `a cut column name still permits a binding established by the exported field path`() {
        val completeEntity = entity.copy(attributes = mapOf("annotations" to "androidx.room.Entity"))
        val property = roomProperty(completeEntity, "value")
        val schemaSymbols = exportedSymbols(completeEntity.name, cutName + "b", "value")

        val facts = linkRoom(listOf(completeEntity, property) + schemaSymbols)

        assertEquals(listOf("schema-entity", "schema-field"), facts.relationships().map { it.subKind })
        assertCutNote(facts, property, "ColumnInfo.name")
    }

    @Test
    fun `a cut table name does not replace an independently resolved database entity use`() {
        val use = Samples.relationship.copy(
            from = NodeRef.OfSymbol(database.id),
            kind = RelationKind.REFERENCES,
            resolution = Resolution.Resolved(NodeRef.OfSymbol(entity.id), Samples.symbol.certainty),
            evidenceClass = EvidenceClass.COMPILER,
        )

        val facts = linkRoom(listOf(entity, database), listOf(Fact.OfRelationship(use)))

        val binding = facts.relationships().single()
        assertEquals("entity", binding.subKind)
        assertEquals(use.resolution, binding.resolution)
        assertEquals(EvidenceClass.COMPILER, binding.evidenceClass)
        assertCutNote(facts, entity, "Entity.tableName")
    }
}
