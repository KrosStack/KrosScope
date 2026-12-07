package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals

class SqlDelightSetOperationsTest {
    private val schema = """
        CREATE TABLE t (id INTEGER NOT NULL, body TEXT NOT NULL);
        CREATE TABLE u (id INTEGER, body TEXT NOT NULL);
        CREATE TABLE other (id TEXT NOT NULL);
    """.trimIndent()

    @Test
    fun `a literal and a table column keep a non nullable scalar result`() {
        listOf("UNION", "UNION ALL", "INTERSECT", "EXCEPT").forEach { operation ->
            assertScalar("SELECT 1 AS id $operation SELECT id FROM t", "Long")
            assertScalar("SELECT id FROM t $operation SELECT 1", "Long")
        }
    }

    @Test
    fun `reused aliases retain the nullability of each branch table`() {
        assertProjection("SELECT r.id FROM t AS r UNION ALL SELECT r.id FROM u AS r", "Long?")
        assertProjection("SELECT r.id FROM u AS r UNION ALL SELECT r.id FROM t AS r", "Long?")
    }

    @Test
    fun `function arguments resolve columns in their own branch`() {
        assertScalar(
            "SELECT length(r.body) AS id FROM t AS r UNION ALL SELECT length(r.body) FROM u AS r",
            "Long",
        )
    }

    @Test
    fun `an outer join makes its branch column nullable`() {
        assertProjection(
            "SELECT r.id FROM t AS l LEFT JOIN t AS r ON l.id = r.id UNION ALL SELECT id FROM t",
            "Long?",
        )
        assertProjection(
            "SELECT id FROM t UNION ALL SELECT r.id FROM t AS l LEFT JOIN t AS r ON l.id = r.id",
            "Long?",
        )
    }

    @Test
    fun `a null branch preserves the table column type`() {
        assertProjection("SELECT id FROM t UNION ALL SELECT NULL", "Long?")
        assertProjection("SELECT NULL AS id UNION ALL SELECT id FROM t", "Long?")
    }

    @Test
    fun `every branch contributes its column nullability`() {
        assertProjection("SELECT id FROM t UNION ALL SELECT id FROM t UNION ALL SELECT id FROM u", "Long?")
    }

    @Test
    fun `a set branch gives an explicit alias precedence over a physical table name`() {
        assertProjection("SELECT t.id FROM t r JOIN other t ON r.id = t.id UNION ALL SELECT NULL", "String?")
    }

    @Test
    fun `incompatible or unknown branch types remain heuristic`() {
        assertProjection(
            "SELECT r.id FROM t AS r UNION ALL SELECT r.id FROM other AS r",
            "Any?",
            Certainty.HEURISTIC,
        )
        assertProjection(
            "SELECT r.id FROM t AS r UNION ALL SELECT r.id FROM missing AS r",
            "Any?",
            Certainty.HEURISTIC,
        )
    }

    private fun symbolsFor(query: String): List<Symbol> {
        val path = "data/db/src/main/sqldelight/com/example/Item.sq"
        val database = ModuleSpec(":data:db", attributes = mapOf("sqldelight.database.Db.package" to "com.example"))
        val workspace = TestWorkspace(mapOf(path to "$schema\n\ncombined:\n$query;\n"), listOf(database))
        return workspace.synthesize(SqlDelightSynthesizer()).first.facts().symbols()
    }

    private fun assertScalar(query: String, type: String) {
        val functions = symbolsFor(query).filter { it.qualifiedName == "com.example.ItemQueries.combined" }
        assertEquals(listOf("public fun combined(): app.cash.sqldelight.Query<$type>"), functions.map { it.signature })
        assertEquals(listOf(Certainty.HEURISTIC), functions.map { it.certainty })
    }

    private fun assertProjection(query: String, type: String, certainty: Certainty = Certainty.HEURISTIC) {
        val symbols = symbolsFor(query)
        val property = symbols.single {
            it.qualifiedName == "com.example.Combined.id" && it.signature?.startsWith("public val") == true
        }
        val functions = symbols.filter { it.qualifiedName == "com.example.ItemQueries.combined" }
        assertEquals("public val id: $type", property.signature)
        assertEquals(certainty, property.certainty)
        assertEquals(listOf(certainty, certainty), functions.map { it.certainty })
    }
}
