package io.github.krosstack.kscope.analyzer.schema.sqldelight

import io.github.krosstack.kscope.analyzer.schema.FakeGraph
import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

class UnknownDatabaseProbeTest {
    @Test
    fun `unknown database ownership never resolves to another databases sole table`() {
        val workspace = TestWorkspace(
            mapOf(
                "db/src/main/a/sqldelight/p/T.sq" to "CREATE TABLE t(id INTEGER);",
                "db/src/main/sqldelight/p/Q.sq" to "q: SELECT id FROM t;",
            ),
            listOf(
                ModuleSpec(
                    ":db",
                    attributes = mapOf(
                        "sqldelight.database.A.package" to "p",
                        "sqldelight.database.A.srcDirs" to "src/main/a",
                        "sqldelight.database.B.package" to "p",
                        "sqldelight.database.B.srcDirs" to "src/main/b",
                    ),
                ),
            ),
        )
        val graph = FakeGraph(workspace.produce(SqlDelightProducer()).facts(), workspace.model)
        val facts = mutableListOf<Fact>()
        SqlDelightLinker().link(graph) { facts += it.facts }
        val answer = facts.relationships().single().resolution

        assertEquals(false, answer is Resolution.Resolved)
        assertEquals("sqldelight.database-ambiguous", (answer as Resolution.NotAnalysed).reason.value)
    }
}
