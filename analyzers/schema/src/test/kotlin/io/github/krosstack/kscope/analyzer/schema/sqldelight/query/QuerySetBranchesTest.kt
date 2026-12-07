package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.resultText
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqFileReader
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlSchema
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlTableReader
import kotlin.test.Test
import kotlin.test.assertEquals

class QuerySetBranchesTest {
    @Test
    fun `resolved branches of every set operation stay heuristic`() {
        listOf("UNION", "UNION ALL", "INTERSECT", "EXCEPT").forEach { operation ->
            assertShape("SELECT id FROM t $operation SELECT id FROM t", "single Long", isGuess = true)
            assertShape("SELECT 1 AS id $operation SELECT id FROM t", "single Long", isGuess = true)
        }
    }

    @Test
    fun `a null values branch contributes an unknown type`() {
        assertShape("SELECT id FROM t UNION ALL VALUES (NULL)", "projection id: Any?", isGuess = true)
    }

    @Test
    fun `a non-null values branch remains unmodelled`() {
        assertShape("SELECT id FROM t UNION ALL VALUES (1)", "projection id: Any?", isGuess = true)
    }

    @Test
    fun `a leading values branch contributes an unknown type`() {
        assertShape("VALUES (NULL) UNION ALL SELECT id FROM t", "projection id: Any?", isGuess = true)
    }

    @Test
    fun `an unmodelled first branch cannot disappear among three branches`() {
        assertShape(
            "VALUES (NULL) UNION ALL SELECT id FROM t UNION ALL SELECT id FROM t",
            "projection id: Any?",
            isGuess = true,
        )
    }

    @Test
    fun `an unmodelled middle branch cannot disappear among three branches`() {
        assertShape(
            "SELECT id FROM t UNION ALL VALUES (NULL) UNION ALL SELECT id FROM t",
            "projection id: Any?",
            isGuess = true,
        )
    }

    @Test
    fun `an unmodelled last branch cannot disappear among three branches`() {
        assertShape(
            "SELECT id FROM t UNION ALL SELECT id FROM t UNION ALL VALUES (NULL)",
            "projection id: Any?",
            isGuess = true,
        )
    }

    @Test
    fun `a nested unmodelled branch retains uncertainty in the outer result`() {
        assertShape(
            "SELECT id FROM t UNION ALL (SELECT id FROM t UNION ALL VALUES (NULL))",
            "projection id: Any?",
            isGuess = true,
        )
    }

    @Test
    fun `a parenthesized values branch retains uncertainty`() {
        assertShape("SELECT id FROM t UNION ALL (VALUES (NULL))", "projection id: Any?", isGuess = true)
    }

    private fun assertShape(query: String, result: String, isGuess: Boolean) {
        val shape = shapeOf(query)
        assertEquals(result, shape.resultText(), query)
        assertEquals(isGuess, shape.isGuess, query)
    }

    private fun shapeOf(query: String): QueryShape {
        val file = SqFileReader.read("CREATE TABLE t (id INTEGER NOT NULL);\nq:\n$query;")
        val tables = file.tables.mapNotNull { SqlTableReader.read(it, file.imports) }
        return QueryAnalyzer(SqlSchema(tables)).shapeOf(file.queries.single())
    }
}
