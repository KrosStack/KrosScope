package io.github.krosstack.kscope.engine.scope

import io.github.krosstack.kscope.engine.TwoRepositoryWorkspace
import io.github.krosstack.kscope.engine.structure.TestGit
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MultiRepositoryScopeTest {
    @BeforeTest
    fun requireGit() = assumeTrue(TestGit.available())

    private fun indexedSources(scope: ScanScope): Set<String> = TwoRepositoryWorkspace().use { workspace ->
        workspace.engine(scope = { scope }).use { engine ->
            engine.update()
            engine.graph().artifacts().map { it.ref.path.value }.filter { it.endsWith(".kt") }.toSet()
        }
    }

    @Test
    fun `include names a repository directory of the workspace`() {
        val sources = indexedSources(ScanScope(include = listOf("application/**")))

        assertEquals(setOf("app/src/main/kotlin/org/example/app/Main.kt"), sources)
    }

    @Test
    fun `exclude names a repository directory of the workspace`() {
        val sources = indexedSources(ScanScope(exclude = listOf("library/**")))

        assertEquals(setOf("app/src/main/kotlin/org/example/app/Main.kt"), sources)
    }

    @Test
    fun `generated marks files by their workspace path`() = TwoRepositoryWorkspace().use { workspace ->
        workspace.engine(scope = { ScanScope(generated = listOf("library/model/**")) }).use { engine ->
            engine.update()

            val generated = engine.graph().artifacts().filter { it.generated != null }.map { it.ref.path.value }

            val expected = setOf("model/build.gradle.kts", "model/src/main/kotlin/org/example/library/Record.kt")
            assertEquals(expected, generated.toSet())
        }
    }

    @Test
    fun `a pattern that matches a file of one repository gives no note for the others`() =
        TwoRepositoryWorkspace().use { workspace ->
            val scope = ScanScope(include = listOf("application/**"), exclude = listOf("library/**"))
            workspace.engine(scope = { scope }).use { engine ->
                val notes = engine.update().diagnostics.filter { it.code.value == "discovery.pattern-matches-nothing" }

                assertEquals(emptyList(), notes.map { it.message })
            }
        }

    @Test
    fun `a pattern that matches no file of any repository gives one note`() =
        TwoRepositoryWorkspace().use { workspace ->
            val scope = ScanScope(include = listOf("application/**", "nowhere/**"))
            workspace.engine(scope = { scope }).use { engine ->
                val notes = engine.update().diagnostics.filter { it.code.value == "discovery.pattern-matches-nothing" }

                assertEquals(1, notes.size, notes.toString())
                assertTrue("nowhere/**" in notes.single().message)
            }
        }
}
