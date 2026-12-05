package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.Certainty
import kotlin.test.Test
import kotlin.test.assertEquals

class SqlDelightUnmodelledSetTest {
    @Test
    fun `an unmodelled set branch contributes an unknown generated property`() {
        val path = "data/db/src/main/sqldelight/com/example/Item.sq"
        val database = ModuleSpec(":data:db", attributes = mapOf("sqldelight.database.Db.package" to "com.example"))
        val text = "CREATE TABLE t (id INTEGER NOT NULL);\ncombined:\n" +
            "SELECT id FROM t UNION ALL VALUES (NULL);\n"
        val workspace = TestWorkspace(mapOf(path to text), listOf(database))
        val symbols = workspace.synthesize(SqlDelightSynthesizer()).first.facts().symbols()
        val functions = symbols.filter { it.qualifiedName == "com.example.ItemQueries.combined" }
        val properties = symbols.filter { it.qualifiedName == "com.example.Combined.id" }

        assertEquals(
            listOf(
                "public fun combined(mapper: (id: Any?) -> T): app.cash.sqldelight.Query<T>",
                "public fun combined(): app.cash.sqldelight.Query<com.example.Combined>",
            ),
            functions.map { it.signature },
        )
        assertEquals(listOf("public val id: Any?"), properties.map { it.signature })
        assertEquals(listOf(Certainty.HEURISTIC, Certainty.HEURISTIC), functions.map { it.certainty })
        assertEquals(listOf(Certainty.HEURISTIC), properties.map { it.certainty })
    }
}
