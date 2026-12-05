package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.ArtifactCategory
import io.github.krosstack.kscope.model.ArtifactType
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.moduleOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ExplorerFactsTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `declaration line numbers are ungrouped while counts keep thousands separators`() {
        val symbol = fixture.symbol("read", line = 1234)
        val map = fixture.map(symbol)

        assertEquals(
            listOf("function in Subject.kt, line 1234"),
            checkNotNull(map.explorerSelection(fixture.fileId, symbol.id.value)).subject.facts,
        )
        assertEquals(
            listOf("File", "29,351 lines of code", "1 declaration"),
            checkNotNull(map.explorerSelection(fixture.fileId)).subject.facts,
        )
    }

    @Test
    fun `a non source file shows lines and source sets count test lines from their stored role`() {
        val file = artifactAt("README.md", lines = 1).copy(
            type = ArtifactType("text", ArtifactCategory.DOCUMENTATION),
        )
        val facts = fixture.facts(emptyList()).let { it.copy(artifacts = it.artifacts + file) }
        val map = WorkspaceMapBuilder(facts).build()

        assertEquals(
            listOf("File", "1 line"),
            checkNotNull(map.explorerSelection("f:repo//README.md")).subject.facts,
        )
        assertEquals(
            listOf("Source set", "1 file", "1 line of tests"),
            checkNotNull(map.explorerSelection("s:repo//:app@checks")).subject.facts,
        )
    }

    @Test
    fun `module and group facts distinguish folders from modules that hold modules`() {
        val child = moduleOf(":feature:x:api", "feature/x/api")
        val feature = moduleOf(":feature", "feature")
        val facts = fixture.facts(emptyList()).let {
            it.copy(
                structure = it.structure.copy(modules = listOf(child, feature), sourceSets = emptyList()),
                artifacts = emptyList(),
            )
        }
        val map = WorkspaceMapBuilder(facts).build()

        assertEquals(
            listOf("Module with modules inside"),
            checkNotNull(map.explorerSelection("m:repo//:feature")).subject.facts,
        )
        assertEquals(
            listOf("Folder of modules"),
            checkNotNull(map.explorerSelection("g:w:/repo//:feature:x")).subject.facts,
        )
    }

    @Test
    fun `zero lines and declarations are absent and a singular file is worded correctly`() {
        val file = artifactAt(fixture.file, fixture.main, lines = 0)
        val facts = fixture.facts(emptyList()).copy(artifacts = listOf(file))
        val subject = checkNotNull(WorkspaceMapBuilder(facts).build().explorerSelection("m:repo//:app")).subject

        assertEquals(listOf("Module", "1 file"), subject.facts)
        assertFalse(subject.facts.any { it.contains("0 ") })
    }

    @Test
    fun `plural units group thousands and separate lines of code from lines of tests`() {
        val facts = fixture.facts(listOf(fixture.symbol("first"), fixture.symbol("second"))).copy(
            artifacts = listOf(
                artifactAt(fixture.file, fixture.main, lines = 1_200),
                artifactAt("app/src/main/Other.kt", fixture.main, lines = 34),
                artifactAt(fixture.testFile, fixture.tests, lines = 2),
                artifactAt("app/src/checks/OtherTest.kt", fixture.tests, lines = 3),
            ),
        )
        val map = WorkspaceMapBuilder(facts).build()

        assertEquals(
            listOf("Module", "4 files", "1,234 lines of code", "5 lines of tests", "2 declarations"),
            checkNotNull(map.explorerSelection("m:repo//:app")).subject.facts,
        )
        assertEquals(
            listOf("Source set", "2 files", "5 lines of tests"),
            checkNotNull(map.explorerSelection("s:repo//:app@checks")).subject.facts,
        )
    }
}
