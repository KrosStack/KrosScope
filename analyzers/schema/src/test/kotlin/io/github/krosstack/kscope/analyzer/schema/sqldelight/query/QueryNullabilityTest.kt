package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.resultText
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqFileReader
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlSchema
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlTableReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun shapeOf(schema: String, query: String): QueryShape {
    val file = SqFileReader.read("$schema\nq:\n$query;")
    val tables = file.tables.mapNotNull { SqlTableReader.read(it, file.imports) }
    return QueryAnalyzer(SqlSchema(tables)).shapeOf(file.queries.single())
}

class QueryNullabilityTest {
    private val schema = "CREATE TABLE t (id INTEGER NOT NULL, body TEXT);"

    @Test
    fun `a function of a nullable column can be null`() {
        assertEquals("projection n: Long?", shapeOf(schema, "SELECT length(body) AS n FROM t").resultText())
        assertEquals("projection n: String?", shapeOf(schema, "SELECT lower(body) AS n FROM t").resultText())
        assertEquals("single Long", shapeOf(schema, "SELECT length('abc') AS n FROM t").resultText())
        assertEquals("single String", shapeOf(schema, "SELECT lower('ABC') AS n FROM t").resultText())
    }

    @Test
    fun `a set operation takes the nullability of every branch`() {
        val shape = shapeOf("", "SELECT 1 AS value UNION ALL SELECT NULL")

        assertEquals("projection value: Long?", shape.resultText())
    }

    @Test
    fun `a whole table with a column of an unknown type is a guess`() {
        val shape = shapeOf("CREATE TABLE t (value GEOMETRY NOT NULL);", "SELECT * FROM t")

        assertTrue(shape.isGuess)
    }

    @Test
    fun `a set operation names a column after the column its first branch reads`() {
        val shape = shapeOf(schema, "SELECT body FROM t UNION ALL SELECT body FROM t")

        assertTrue(shape.resultText().startsWith("projection body:"), shape.resultText())
    }
}
