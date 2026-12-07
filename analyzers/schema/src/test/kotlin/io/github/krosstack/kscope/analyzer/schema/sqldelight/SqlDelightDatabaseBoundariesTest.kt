package io.github.krosstack.kscope.analyzer.schema.sqldelight

import io.github.krosstack.kscope.analyzer.schema.FakeGraph
import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis.SqlDelightSynthesizer
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FIRST = "data/db/src/main/projectA/sqldelight/com/a/Test.sq"
private const val SECOND = "data/db/src/main/projectB/sqldelight/com/b/Test.sq"

private val twoDatabases = ModuleSpec(
    ":data:db",
    attributes = mapOf(
        "sqldelight.database.DatabaseA.package" to "com.example",
        "sqldelight.database.DatabaseA.srcDirs" to "src/main/projectA",
        "sqldelight.database.DatabaseB.package" to "com.example",
        "sqldelight.database.DatabaseB.srcDirs" to "src/main/projectB",
    ),
)

private fun definition(column: String) = "CREATE TABLE item ($column INTEGER NOT NULL);\n\nall:\nSELECT * FROM item;\n"

private val workspace = TestWorkspace(
    mapOf(FIRST to definition("title"), SECOND to definition("price")),
    listOf(twoDatabases),
)

class SqlDelightDatabaseBoundariesTest {
    @Test
    fun `a query is linked to the table of its own database`() {
        val graph = FakeGraph(workspace.produce(SqlDelightProducer()).facts(), workspace.model)
        val answers = mutableListOf<FactBatch>()
        SqlDelightLinker().link(graph) { answers += it }

        val relationships = answers.facts().relationships()

        assertEquals(2, relationships.size)
        relationships.forEach { relationship ->
            val resolved = relationship.resolution as Resolution.Resolved
            val owner = (relationship.from as NodeRef.OfSymbol).id.value.substringAfter("sqldelight/queries/")
            val table = (resolved.target as NodeRef.OfSymbol).id.value.substringAfter("sqldelight/tables/")
            assertEquals(owner.split("/").take(2), table.split("/").take(2))
            assertEquals(Certainty.EXACT, resolved.certainty)
        }
    }

    @Test
    fun `the rows of a query are the class of the table of its own database`() {
        val sources = workspace.synthesize(SqlDelightSynthesizer()).second

        assertTrue(sources.any { "Query<com.a.Item>" in it.text }, sources.joinToString { it.text })
        assertTrue(sources.any { "Query<com.b.Item>" in it.text }, sources.joinToString { it.text })
        assertEquals(1, sources.count { "Query<com.a.Item>" in it.text })
    }
}
