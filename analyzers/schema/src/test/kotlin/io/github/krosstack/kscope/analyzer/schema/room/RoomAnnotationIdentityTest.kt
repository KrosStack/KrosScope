package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.analyzer.schema.FakeGraph
import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestRepository
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Fact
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

class RoomAnnotationIdentityTest {
    private val users = type("Users", "Entity", "Entity.tableName", "users")
    private val audit = type("Audit", "Entity", "Entity.tableName", "audit")
    private val dao = type("Dao", "Dao", "", "")
    private val database = type("Database", "Database", "", "")
    private val accessor = database.copy(
        id = SymbolIdentity.workspace(
            TestRepository.moduleId(":data"),
            "main",
            SymbolDescriptor().namespace("p").type(database.name).method("dao"),
        ).toSymbolId(),
        name = "dao",
        qualifiedName = "p.Database.dao",
        kind = SymbolKind("kotlin.function", SymbolCategory.CALLABLE),
        container = database.id,
        attributes = emptyMap(),
    )

    @Test
    fun `only the Room Query argument decides the queried table`() {
        val method = query("SELECT COUNT(*) FROM users")

        val bindings = link(method).relationships().filter { it.subKind == "query-table" }

        assertEquals(listOf(NodeRef.OfSymbol(users.id)), bindings.map { (it.resolution as Resolution.Resolved).target })
    }

    @Test
    fun `a qualified truncated Room Query is reported instead of linked`() {
        val method = query("SELECT COUNT(*) FROM users").copy(
            attributes = query("SELECT COUNT(*) FROM users").attributes +
                ("annotation.androidx.room.Query.value.truncated" to "true"),
        )

        val facts = link(method)

        assertEquals(
            listOf(users to "entity", audit to "entity", dao to "dao").map { (target, subKind) ->
                use(database, target).copy(kind = RelationKind.BINDS, subKind = subKind, attributes = emptyMap())
            },
            facts.relationships(),
        )
        assertEquals(
            listOf("room.query-truncated"),
            facts.filterIsInstance<Fact.OfDiagnostic>().map { it.value.code.value },
        )
    }

    @Test
    fun `qualified Entity arguments retain explicit table identity`() {
        val workspace = TestWorkspace(emptyMap(), listOf(ModuleSpec(":data")))
        val graph = FakeGraph(listOf(Fact.OfSymbol(users)), workspace.model)
        val classes = RoomClasses(graph)

        assertEquals("users", classes.tableOf(users))
        assertEquals(true, classes.hasExplicitTable(users))
    }

    private fun query(sql: String): Symbol = dao.copy(
        id = SymbolIdentity.workspace(
            TestRepository.moduleId(":data"),
            "main",
            SymbolDescriptor().namespace("p").type("Dao").method("count"),
        ).toSymbolId(),
        name = "count",
        qualifiedName = "p.Dao.count",
        kind = SymbolKind("kotlin.function", SymbolCategory.CALLABLE),
        container = dao.id,
        attributes = mapOf(
            "annotations" to "androidx.room.Query other.Query",
            "annotation.androidx.room.Query.value" to sql,
            "annotation.other.Query.value" to "SELECT COUNT(*) FROM audit",
        ),
    )

    private fun link(method: Symbol): List<Fact> {
        val workspace = TestWorkspace(emptyMap(), listOf(ModuleSpec(":data")))
        val facts = listOf(database, users, audit, dao, accessor, method).map { Fact.OfSymbol(it) } + listOf(
            Fact.OfRelationship(use(database, users)),
            Fact.OfRelationship(use(database, audit)),
            Fact.OfRelationship(use(accessor, dao)),
        )
        val out = mutableListOf<Fact>()
        RoomLinker().link(FakeGraph(facts, workspace.model)) { out += it.facts }
        return out
    }

    private fun use(from: Symbol, target: Symbol): Relationship = Samples.relationship.copy(
        from = NodeRef.OfSymbol(from.id),
        kind = RelationKind.TYPE_USES,
        resolution = Resolution.Resolved(NodeRef.OfSymbol(target.id), Certainty.EXACT),
    )

    private fun type(name: String, annotation: String, argument: String, value: String): Symbol = Samples.symbol.copy(
        id = SymbolIdentity.workspace(
            TestRepository.moduleId(":data"),
            "main",
            SymbolDescriptor().namespace("p").type(name),
        ).toSymbolId(),
        name = name,
        qualifiedName = "p.$name",
        kind = SymbolKind("kotlin.class", SymbolCategory.TYPE),
        container = null,
        attributes = mapOf(
            "annotations" to "androidx.room.$annotation other.$annotation",
        ) + if (argument.isEmpty()) {
            emptyMap()
        } else {
            mapOf(
                "annotation.androidx.room.$argument" to value,
                "annotation.other.$argument" to "other",
            )
        },
    )
}
