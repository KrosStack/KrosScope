package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SqlDelightInferenceCertaintyTest {
    @Test
    fun `a shadowing CTE produces heuristic functions and properties with a diagnostic`() {
        assertProjection("WITH t AS (SELECT 'x' AS id) SELECT id FROM t", "Any?", Certainty.HEURISTIC)
    }

    @Test
    fun `an incomplete derived star produces no truncated row or mapper`() {
        assertUnknown("SELECT * FROM t JOIN (SELECT 'x' AS extra) d")
        assertUnknown("SELECT t.*, d.* FROM t JOIN (SELECT 'x' AS extra) d")
    }

    @Test
    fun `an unsupported nested argument makes the generated property and mapper heuristic`() {
        assertProjection("SELECT length(COALESCE(id,0)) AS id FROM t", "Long?", Certainty.HEURISTIC)
    }

    @Test
    fun `a scalar cast generates the known nullable target and exact mapper`() {
        assertProjection("SELECT CAST(1 AS INTEGER) AS id", "Long?", Certainty.EXACT)
    }

    private fun assertUnknown(query: String) {
        val facts = factsFor(query)
        val functions = facts.symbols().filter { it.qualifiedName == "com.example.ItemQueries.q" }
        assertEquals(listOf("public fun q(): app.cash.sqldelight.Query<Any>"), functions.map { it.signature })
        assertEquals(listOf(Certainty.HEURISTIC), functions.map { it.certainty })
        assertEquals(emptyList(), facts.symbols().filter { it.qualifiedName?.startsWith("com.example.Q.") == true })
        assertDiagnostic(facts, isExpected = true)
    }

    private fun assertProjection(query: String, type: String, certainty: Certainty) {
        val facts = factsFor(query)
        val symbols = facts.symbols()
        val functions = symbols.filter { it.qualifiedName == "com.example.ItemQueries.q" }
        val properties = symbols.filter { it.qualifiedName == "com.example.Q.id" }
        assertEquals(
            listOf(
                "public fun q(mapper: (id: $type) -> T): app.cash.sqldelight.Query<T>",
                "public fun q(): app.cash.sqldelight.Query<com.example.Q>",
            ),
            functions.map { it.signature },
        )
        assertEquals(listOf("public val id: $type"), properties.map { it.signature })
        assertEquals(listOf(certainty, certainty), functions.map { it.certainty })
        assertEquals(listOf(certainty), properties.map { it.certainty })
        assertDiagnostic(facts, isExpected = certainty == Certainty.HEURISTIC)
    }

    private fun assertDiagnostic(facts: List<Fact>, isExpected: Boolean) {
        val notes = facts.filterIsInstance<Fact.OfDiagnostic>()
            .filter { it.value.code.value == "sqldelight.query-shape-uncertain" }
        assertEquals(if (isExpected) 1 else 0, notes.size)
        assertTrue(notes.all { "q" in it.value.message && "Item.sq" in it.value.message })
    }

    private fun factsFor(query: String): List<Fact> {
        val path = "data/db/src/main/sqldelight/com/example/Item.sq"
        val database = ModuleSpec(":data:db", attributes = mapOf("sqldelight.database.Db.package" to "com.example"))
        val text = "CREATE TABLE t (id INTEGER NOT NULL);\nq:\n$query;\n"
        return TestWorkspace(mapOf(path to text), listOf(database))
            .synthesize(SqlDelightSynthesizer()).first.facts()
    }
}
