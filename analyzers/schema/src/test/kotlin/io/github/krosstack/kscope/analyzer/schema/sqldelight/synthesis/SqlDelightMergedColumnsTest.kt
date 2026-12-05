package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals

class SqlDelightMergedColumnsTest {
    @Test
    fun `a using column generates the scalar query API with a typed bind`() {
        val functions = functionsFor("SELECT id FROM t JOIN other USING(id) WHERE id = ?")

        assertEquals(
            listOf("public fun merged(id: Long): app.cash.sqldelight.Query<Long>"),
            functions.map { it.signature },
        )
        assertEquals(listOf(Certainty.EXACT), functions.map { it.certainty })
    }

    @Test
    fun `a natural column generates the scalar query API`() {
        val functions = functionsFor("SELECT id FROM t NATURAL JOIN other")

        assertEquals(listOf("public fun merged(): app.cash.sqldelight.Query<Long>"), functions.map { it.signature })
        assertEquals(listOf(Certainty.EXACT), functions.map { it.certainty })
    }

    @Test
    fun `a merged column in a set keeps the generated scalar heuristic`() {
        val functions = functionsFor("SELECT id FROM t JOIN other USING(id) UNION ALL SELECT id FROM t")

        assertEquals(listOf("public fun merged(): app.cash.sqldelight.Query<Long>"), functions.map { it.signature })
        assertEquals(listOf(Certainty.HEURISTIC), functions.map { it.certainty })
    }

    private fun functionsFor(query: String): List<Symbol> {
        val path = "data/db/src/main/sqldelight/com/example/Item.sq"
        val database = ModuleSpec(":data:db", attributes = mapOf("sqldelight.database.Db.package" to "com.example"))
        val schema = "CREATE TABLE t (id INTEGER NOT NULL); CREATE TABLE other (id INTEGER NOT NULL);"
        val workspace = TestWorkspace(mapOf(path to "$schema\nmerged:\n$query;\n"), listOf(database))
        return workspace.synthesize(SqlDelightSynthesizer()).first.facts().symbols()
            .filter { it.qualifiedName == "com.example.ItemQueries.merged" }
    }
}
