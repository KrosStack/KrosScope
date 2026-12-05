package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.analyzer.schema.FakeGraph
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import kotlin.test.Test
import kotlin.test.assertEquals

class RoomQueryScopeProbeTest {
    private val first = ModuleId("first//:db")
    private val second = ModuleId("second//:db")

    @Test
    fun `a query only binds entities of the database owning its DAO`() {
        assertEquals(listOf(type(first, "User", "Entity").id.value), targets("SELECT * FROM users"))
    }

    @Test
    fun `SQL strings and comments do not name query tables`() {
        listOf(
            "SELECT 'FROM users' AS message",
            "SELECT 1 -- FROM users",
            "SELECT 1 /* FROM users */",
            "SELECT 'it''s FROM users' AS message",
        ).forEach { sql ->
            assertEquals(emptyList(), targets(sql), sql)
        }
    }

    @Test
    fun `quoted table identifiers remain table evidence`() {
        assertEquals(listOf(type(first, "User", "Entity").id.value), targets("SELECT * FROM `users`"))
    }

    @Test
    fun `SQLite equality operators preserve query table bindings`() {
        listOf("=", "==", "IS", "IS NOT").forEach { operator ->
            val sql = "SELECT * FROM users WHERE id $operator :id"

            assertEquals(listOf(type(first, "User", "Entity").id.value), targets(sql), sql)
        }
    }

    @Test
    fun `SQLite postfix null predicates preserve query table bindings`() {
        listOf("NOT NULL", "NOTNULL", "IS NOT NULL", "not /* predicate */ null").forEach { predicate ->
            val sql = "SELECT * FROM users WHERE id $predicate"

            assertEquals(listOf(type(first, "User", "Entity").id.value), targets(sql), sql)
        }
    }

    @Test
    fun `SQLite operators in strings and comments do not name tables`() {
        val sql = "SELECT 'FROM users WHERE id == :id', 'IS :id', 'FROM users WHERE id NOT NULL' " +
            "/* FROM users WHERE id IS :id OR id NOT NULL */"

        assertEquals(emptyList(), targets(sql))
    }

    private fun targets(sql: String): List<String> {
        val graph = FakeGraph(facts(sql), TestWorkspace(emptyMap(), emptyList()).model)
        val output = mutableListOf<Fact>()
        RoomLinker().link(graph) { output += it.facts }
        return output.relationships().filter { it.subKind == "query-table" }.map {
            ((it.resolution as Resolution.Resolved).target as NodeRef.OfSymbol).id.value
        }.sorted()
    }

    private fun facts(sql: String): List<Fact> = listOf(first, second).flatMap { module ->
        val database = type(module, "Database", "Database")
        val entity = type(module, "User", "Entity")
        val dao = type(module, "UserDao", "Dao")
        val accessor = member(module, database, "users")
        val query = member(module, dao, "query").copy(attributes = mapOf("annotation.Query.value" to sql))
        val symbols = listOf(database, entity, dao, accessor) + listOf(query).filter { module == first }
        symbols.map { Fact.OfSymbol(it) } + listOf(
            Fact.OfRelationship(use(database, entity)),
            Fact.OfRelationship(use(accessor, dao)),
        )
    }

    private fun type(module: ModuleId, name: String, annotation: String): Symbol = Samples.symbol.copy(
        id = SymbolIdentity.workspace(module, "main", SymbolDescriptor().namespace("p").type(name)).toSymbolId(),
        name = name,
        qualifiedName = "p.$name",
        kind = SymbolKind("kotlin.class", SymbolCategory.TYPE),
        container = null,
        attributes = mapOf("annotations" to "androidx.room.$annotation", "annotation.Entity.tableName" to "users"),
    )

    private fun member(module: ModuleId, owner: Symbol, name: String): Symbol = owner.copy(
        id = SymbolIdentity.workspace(
            module,
            "main",
            SymbolDescriptor().namespace("p").type(owner.name).method(name),
        ).toSymbolId(),
        name = name,
        qualifiedName = "${owner.qualifiedName}.$name",
        kind = SymbolKind("kotlin.function", SymbolCategory.CALLABLE),
        container = owner.id,
        attributes = emptyMap(),
    )

    private fun use(from: Symbol, target: Symbol): Relationship = Samples.relationship.copy(
        from = NodeRef.OfSymbol(from.id),
        kind = RelationKind.TYPE_USES,
        resolution = Resolution.Resolved(NodeRef.OfSymbol(target.id), Certainty.EXACT),
    )
}
