package io.github.krosstack.kscope.analyzer.schema.sqldelight.query

import io.github.krosstack.kscope.analyzer.schema.resultText
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqFileReader
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlParsing
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlSchema
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlTableReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class QueryInferenceCertaintyTest {
    @Test
    fun `a CTE cannot borrow its shadowed physical table type`() {
        assertProjection("WITH t AS (SELECT 'x' AS id) SELECT id FROM t", "Any?", isGuess = true)
    }

    @Test
    fun `derived sources cannot disappear from a star projection`() {
        listOf(
            "SELECT * FROM t JOIN (SELECT 'x' AS extra) d",
            "SELECT * FROM (SELECT 'x' AS extra) d JOIN t",
            "SELECT t.*, d.* FROM t JOIN (SELECT 'x' AS extra) d",
            "SELECT id, d.* FROM t JOIN (SELECT 'x' AS extra) d",
            "SELECT * FROM (SELECT 'x' AS extra) d",
        ).forEach { query ->
            val shape = shapeOf(query)
            assertIs<QueryResult.Unknown>(shape.result, query)
            assertTrue(shape.isGuess, query)
        }
        assertEquals(2, assertNotNull(SqlParsing.parse("SELECT * FROM t JOIN (SELECT 'x' AS extra) d")).tables.size)
    }

    @Test
    fun `an unknown source cannot establish an unqualified column type`() {
        assertProjection("SELECT id FROM t JOIN (SELECT 'x' AS id) d", "Any?", isGuess = true)
    }

    @Test
    fun `nested unsupported arguments retain nullability uncertainty`() {
        assertProjection("SELECT length(COALESCE(id,0)) AS id FROM t", "Long?", isGuess = true)
        assertProjection("SELECT length(lower(COALESCE(id,0))) AS id FROM t", "Long?", isGuess = true)
        assertProjection("SELECT instr('x', COALESCE(id,0)) AS id FROM t", "Long?", isGuess = true)
        assertProjection("SELECT replace('x', 'y', COALESCE(id,0)) AS id FROM t", "String?", isGuess = true)
        assertProjection("SELECT lower(COALESCE(id,0)) AS id FROM t", "String?", isGuess = true)
    }

    @Test
    fun `all value dependent function arguments contribute uncertainty`() {
        val shape = shapeOf("SELECT max(id, COALESCE(id,0)) AS id FROM t")
        assertEquals("projection id: Long?", shape.resultText())
        assertTrue(assertIs<QueryResult.Projection>(shape.result).columns.single().type.isGuess)
        assertTrue(shape.isGuess)
    }

    @Test
    fun `ordinary casts retain their target mapping with conservative nullability`() {
        assertProjection("SELECT CAST(1 AS INTEGER) AS id", "Long?", isGuess = false)
        assertProjection("SELECT CAST(1 AS TEXT) AS id", "String?", isGuess = false)
        assertProjection("SELECT CAST(1 AS GEOMETRY) AS id", "Any?", isGuess = true)
    }

    @Test
    fun `known nullable arguments retain exact function nullability`() {
        assertProjection("SELECT length(body) AS id FROM t", "Long?", isGuess = false)
        assertProjection("SELECT lower(body) AS id FROM t", "String?", isGuess = false)
    }

    @Test
    fun `fixed function types and known non-null arguments remain exact`() {
        listOf("count(COALESCE(id,0))", "total(COALESCE(id,0))", "hex(COALESCE(id,0))", "length(id)")
            .zip(listOf("Long", "Double", "String", "Long")) { expression, type ->
                val shape = shapeOf("SELECT $expression AS id FROM t")
                assertEquals("single $type", shape.resultText())
                assertEquals(false, shape.isGuess)
            }
        assertProjection("SELECT avg(COALESCE(id,0)) AS id FROM t", "Double?", isGuess = false)
    }

    @Test
    fun `schema qualification still bypasses CTE shadowing`() {
        val shape = shapeOf("WITH t AS (SELECT 'x' AS id) SELECT id FROM main.t")
        assertEquals("single Long", shape.resultText())
        assertEquals(false, shape.isGuess)
    }

    private fun assertProjection(query: String, written: String, isGuess: Boolean) {
        val shape = shapeOf(query)
        val column = assertIs<QueryResult.Projection>(shape.result, query).columns.single()
        assertEquals("id", column.name, query)
        assertEquals(written, column.type.written, query)
        assertTrue(column.type.isNullable, query)
        assertEquals(isGuess, column.type.isGuess, query)
        assertEquals(isGuess, shape.isGuess, query)
    }

    private fun shapeOf(query: String): QueryShape {
        assertNotNull(SqlParsing.parse(query), query)
        val file = SqFileReader.read("CREATE TABLE t (id INTEGER NOT NULL, body TEXT);\nq:\n$query;")
        val tables = file.tables.mapNotNull { SqlTableReader.read(it, file.imports) }
        return QueryAnalyzer(SqlSchema(tables)).shapeOf(file.queries.single())
    }
}
