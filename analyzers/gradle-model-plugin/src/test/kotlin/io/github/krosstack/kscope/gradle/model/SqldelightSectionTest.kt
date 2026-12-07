package io.github.krosstack.kscope.gradle.model

import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

open class FakeSqldelightDatabase(val name: String, val packageName: String, val srcDirs: List<File>)

open class FakeSqldelightExtension(val databases: List<FakeSqldelightDatabase>)

class SqldelightSectionTest {
    private val directory: Path = Files.createTempDirectory("kscope-sqldelight-section")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `the source directories of every database are described`() {
        val projectDir = directory.resolve("data").toFile().also { it.mkdirs() }
        val project = ProjectBuilder.builder()
            .withProjectDir(projectDir)
            .withGradleUserHomeDir(directory.resolve("home").toFile())
            .build()
        val databases = listOf(
            FakeSqldelightDatabase("DatabaseB", "b.db", listOf(File(projectDir, "src/main/sqldelight/projectB"))),
            FakeSqldelightDatabase(
                "DatabaseA",
                "a.db",
                listOf(File(projectDir, "src/main/sqldelight/projectA"), File(projectDir, "shared/sq")),
            ),
        )
        project.extensions.add("sqldelight", FakeSqldelightExtension(databases))

        val generators = ProjectDocument(project, KscopeProjectState.of(project)).build()["generators"] as Map<*, *>
        val described = (generators["sqldelightDatabases"] as List<*>).map { it as Map<*, *> }

        assertEquals(listOf("DatabaseA", "DatabaseB"), described.map { it["name"] })
        val root = Values.slashPath(projectDir)
        assertEquals(
            listOf(
                listOf("$root/shared/sq", "$root/src/main/sqldelight/projectA"),
                listOf("$root/src/main/sqldelight/projectB"),
            ),
            described.map { it["srcDirs"] },
        )
    }
}
