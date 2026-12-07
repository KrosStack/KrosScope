package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class DirectoryIdentityTest {
    @Test
    fun `a split directory chain and a lower shared prefix preserve every existing identity`() {
        val fixture = ExplorerFixture()
        val path = "app/src/main/shared/a/b/Subject.kt"
        val original = fixture.symbol("subject")
        val declaration = assertNotNull(original.declaration)
        val symbol = original.copy(declaration = declaration.copy(artifact = artifactAt(path, fixture.main).ref))
        val facts = fixture.facts(listOf(symbol)).copy(
            artifacts = listOf(
                artifactAt(path, fixture.main),
                artifactAt("app/src/main/shared/other/Other.kt", fixture.main),
            ),
        )
        val before = WorkspaceMapBuilder(facts).build()
        val after = WorkspaceMapBuilder(
            facts.copy(
                artifacts = facts.artifacts + listOf(
                    artifactAt("app/src/main/shared/a/sibling/Added.kt", fixture.main),
                    artifactAt("app/src/main/Above.kt", fixture.main),
                ),
            ),
        ).build()
        val directory = before.explorer.tree.nodes.values.single { it.label == "a/b" }
        val split = after.explorer.tree.nodes.values.single { it.label == "b" }

        assertEquals(directory.id, split.id)
        assertNotEquals(directory.label, split.label)
        val ids = listOf("m:${fixture.module.id.value}", "s:${fixture.main.id.value}", directory.id, "f:repo//$path")
        ids.forEach { id ->
            assertEquals(id, assertNotNull(before.explorerSelection(id)).node)
            assertEquals(id, assertNotNull(after.explorerSelection(id)).node)
        }
        val first = assertNotNull(before.explorerSelection("f:repo//$path", symbol.id.value)).trail.last()
        val next = assertNotNull(after.explorerSelection("f:repo//$path", symbol.id.value)).trail.last()
        assertEquals(first, next)
        assertEquals(symbol.id.value, next.symbol)
    }
}
