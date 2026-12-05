package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.Certainty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val PATH = "data/db/src/main/sqldelight/com/example/Item.sq"

private val database = ModuleSpec(":data:db", attributes = mapOf("sqldelight.database.Db.package" to "com.example"))

private fun synthesize(text: String) = TestWorkspace(mapOf(PATH to text), listOf(database))
    .synthesize(SqlDelightSynthesizer())

class SqlDelightQueryStubsTest {
    @Test
    fun `a schema qualified alias retains its scalar and bind types`() {
        val (batches, _) = synthesize(
            "CREATE TABLE t (id INTEGER NOT NULL);\nq:\nSELECT main.r.id FROM t r WHERE main.r.id = ?;\n",
        )
        val functions = batches.facts().symbols().filter { it.qualifiedName == "com.example.ItemQueries.q" }

        assertEquals(listOf("public fun q(id: Long): app.cash.sqldelight.Query<Long>"), functions.map { it.signature })
        assertEquals(listOf(Certainty.EXACT), functions.map { it.certainty })
    }

    @Test
    fun `the mapper of a query escapes the names of the columns it takes`() {
        val (_, sources) = synthesize(
            "CREATE TABLE item (\"when\" INTEGER NOT NULL, title TEXT NOT NULL);\n\nall:\nSELECT * FROM item;\n",
        )

        assertTrue(sources.any { "mapper: (`when`: Long, title: String) -> T" in it.text })
    }

    @Test
    fun `a property of a projection with a guessed type is heuristic`() {
        val (batches, _) = synthesize(
            "CREATE TABLE item (id INTEGER NOT NULL);\n\nday:\nSELECT date('now') AS day, id FROM item;\n",
        )

        val properties = batches.facts().symbols().filter { it.qualifiedName?.startsWith("com.example.Day.") == true }
        val certainties = properties.filter { it.signature?.startsWith("public val") == true }
            .associate { it.qualifiedName to it.certainty }

        assertEquals(Certainty.HEURISTIC, certainties["com.example.Day.day"])
        assertEquals(Certainty.EXACT, certainties["com.example.Day.id"])
    }
}
