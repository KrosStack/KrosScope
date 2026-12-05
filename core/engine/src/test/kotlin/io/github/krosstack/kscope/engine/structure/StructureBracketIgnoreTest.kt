package io.github.krosstack.kscope.engine.structure

import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StructureBracketIgnoreTest {
    private fun buildsBelowArea(ignoreRules: String, ignoredDirectory: String): List<String> {
        assumeTrue(TestGit.available())
        return StructureWorkspace().use { workspace ->
            TestGit.output(workspace.root, "init", "-q")
            workspace.file(".gitignore", ignoreRules)
            workspace.file("area/$ignoredDirectory/settings.gradle.kts")
            workspace.file("area/kept/settings.gradle.kts")

            val found = StructureScanner(4).scan(workspace.root.resolve("area"))

            assertNull(found.ignoreRulesNotice)
            found.builds.map { it.directory }
        }
    }

    @Test
    fun `a class that holds an opening bracket ignores the directory it names`() {
        assertEquals(listOf("kept"), buildsBelowArea("[[]cache/\n", "[cache"))
    }

    @Test
    fun `a POSIX class ignores the directories it names`() {
        assertEquals(listOf("kept"), buildsBelowArea("[[:digit:]]cache/\n", "1cache"))
    }

    @Test
    fun `a negated class and a range keep their meaning`() {
        assertEquals(listOf("kept"), buildsBelowArea("[!a-c]cache/\n", "dcache"))
    }

    @Test
    fun `direct inspection below a directory ignored by a negated class with a leading hyphen keeps builds visible`() {
        assumeTrue(TestGit.available())
        StructureWorkspace().use { workspace ->
            TestGit.output(workspace.root, "init", "-q")
            workspace.file(".gitignore", "[!-a]cache/\n")
            workspace.file("Zcache/project/settings.gradle.kts")
            workspace.file("Zcache/project/child/settings.gradle.kts")

            val found = StructureScanner(4).scan(workspace.root.resolve("Zcache/project"))

            assertEquals(listOf(".", "child"), found.builds.map { it.directory })
            assertEquals(0, found.ignoredDirectoriesSkipped)
            assertNull(found.ignoreRulesNotice)
        }
    }
}
