package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.analyzer.schema.FakeGraph
import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.Render
import io.github.krosstack.kscope.analyzer.schema.Resources
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.ModuleId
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

private fun database(module: String): Symbol = Samples.symbol.copy(
    id = SymbolIdentity.workspace(ModuleId(module), "main", SymbolDescriptor().namespace("p").type("Database"))
        .toSymbolId(),
    kind = SymbolKind("kotlin.class", SymbolCategory.TYPE),
    name = "Database",
    qualifiedName = "p.Database",
    container = null,
    scope = Scope(),
    attributes = mapOf("annotations" to "androidx.room.Database"),
)

private fun exportedSchemas(vararg databases: Symbol): List<String> {
    val workspace = TestWorkspace(
        mapOf("b/schemas/p.Database/1.json" to Resources.text("room/1.json")),
        listOf(ModuleSpec(":b"), ModuleSpec(":c")),
    )
    val facts = workspace.produce(RoomSchemaProducer()).facts() + databases.map { Fact.OfSymbol(it) }
    val out = mutableListOf<Fact>()
    RoomLinker().link(FakeGraph(facts, workspace.model, workspace.artifacts)) { out += it.facts }
    return out.relationships().filter { it.subKind == "exported-schema" }
        .map { Render.node(it.from) + " -> " + Render.node((it.resolution as Resolution.Resolved).target) }
}

class RoomRepositoriesTest {
    @Test
    fun `a database of another repository is not bound to the schema of a repository that has none for it`() {
        assertEquals(emptyList(), exportedSchemas(database("other//:a")))
    }

    @Test
    fun `a schema directory outside the module of the database still binds within the repository`() {
        assertEquals(1, exportedSchemas(database("repo//:c")).size)
    }
}
