package io.github.krosstack.kscope.analyzer.schema.sqldelight

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals

class MutationReadsProbeTest {
    @Test
    fun `mutations retain reads of their own target table`() {
        val statements = listOf(
            "INSERT INTO t SELECT * FROM t",
            "UPDATE t SET id = (SELECT max(id) FROM t)",
            "DELETE FROM t WHERE id IN (SELECT id FROM t)",
        )
        statements.forEach { sql ->
            assertEquals(listOf("read:t", "write:t"), references(sql), sql)
        }
    }

    @Test
    fun `a mutation without a read source only writes its target`() {
        assertEquals(listOf("write:t"), references("INSERT INTO t VALUES (1)"))
    }

    private fun references(sql: String): List<String> {
        val workspace = TestWorkspace(
            mapOf("db/src/main/sqldelight/p/T.sq" to "CREATE TABLE t(id INTEGER); q: $sql;"),
            listOf(ModuleSpec(":db", attributes = mapOf("sqldelight.database.Db.package" to "p"))),
        )
        return workspace.produce(SqlDelightProducer()).facts().filterIsInstance<Fact.OfSymbolicReference>()
            .map { "${it.value.subKind}:${it.value.key}" }.distinct().sorted()
    }
}
