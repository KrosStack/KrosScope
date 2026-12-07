package io.github.krosstack.kscope.analyzer.gradle.mapping

import io.github.krosstack.kscope.analyzer.gradle.BuildDocument
import io.github.krosstack.kscope.analyzer.gradle.GeneratorsDocument
import io.github.krosstack.kscope.analyzer.gradle.ModelDocuments
import io.github.krosstack.kscope.analyzer.gradle.ProjectDocument
import io.github.krosstack.kscope.analyzer.gradle.SUPPORTED_SCHEMA
import io.github.krosstack.kscope.analyzer.gradle.SqldelightDatabaseDocument
import kotlin.test.Test
import kotlin.test.assertEquals

class SqldelightMappingTest {
    private fun attributesOf(vararg databases: SqldelightDatabaseDocument) = ModuleAttributes.of(
        ProjectDocument(
            schema = SUPPORTED_SCHEMA,
            path = ":data",
            dir = "/work/data",
            buildDir = "/work/data/build",
            build = BuildDocument(name = "work", rootDir = "/work"),
            generators = GeneratorsDocument(sqldelightDatabases = databases.toList()),
        ),
    ).filterKeys { it.startsWith("sqldelight.") }

    @Test
    fun `the source directories of a database become module relative attributes`() {
        val attributes = attributesOf(
            SqldelightDatabaseDocument(
                "DatabaseA",
                "a.db",
                listOf("/work/data/src/main/sqldelight/projectB", "/work/data/src/main/sqldelight/projectA"),
            ),
            SqldelightDatabaseDocument("DatabaseB", "b.db", listOf("/work/data/shared")),
        )

        assertEquals(
            mapOf(
                "sqldelight.database.DatabaseA.package" to "a.db",
                "sqldelight.database.DatabaseA.srcDirs" to "src/main/sqldelight/projectA,src/main/sqldelight/projectB",
                "sqldelight.database.DatabaseB.package" to "b.db",
                "sqldelight.database.DatabaseB.srcDirs" to "shared",
            ),
            attributes,
        )
    }

    @Test
    fun `a source directory outside the module marks the directories as unread`() {
        val attributes = attributesOf(SqldelightDatabaseDocument("Db", "x.db", listOf("/elsewhere/sq")))

        assertEquals(
            mapOf("sqldelight.database.Db.package" to "x.db", "sqldelight.database.Db.srcDirsUnread" to "true"),
            attributes,
        )
    }

    @Test
    fun `the document of the model plugin carries the source directories`() {
        val json = """[{"schema":1,"path":":d","dir":"/w/d","buildDir":"/w/d/build","build":{"name":"w","rootDir":"/w"},
            "generators":{"sqldelightDatabases":[{"name":"Db","packageName":"x","srcDirs":["/w/d/sq"]}]}}]"""

        val database = ModelDocuments.parse(json).single().generators.sqldelightDatabases.single()

        assertEquals(listOf("/w/d/sq"), database.srcDirs)
    }
}
