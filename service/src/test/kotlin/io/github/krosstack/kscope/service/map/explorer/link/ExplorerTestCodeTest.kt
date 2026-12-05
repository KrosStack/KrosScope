package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerTestCodeTest {
    @Test
    fun `a mixed main file is not test code`() {
        val world = RelationsWorld()
        val normal = world.symbol(":app", "normal")
        val neighbour = world.symbol(":app", "check")
        world.symbols[world.symbols.lastIndex] = neighbour.copy(
            declaration = normal.declaration,
            flags = setOf(SymbolFlag.TEST),
        )
        val index = world.map().explorer

        val file = NodeRef.OfArtifact(checkNotNull(normal.declaration).artifact)
        assertFalse(ExplorerTestCode(index).isTest(file, normal.scope.sourceSet))
    }

    @Test
    fun `a main file containing only flagged declarations is test code`() {
        val world = RelationsWorld()
        val normal = world.symbol(":app", "normal")
        world.symbols[0] = normal.copy(flags = setOf(SymbolFlag.TEST))
        val index = world.map().explorer

        val file = NodeRef.OfArtifact(checkNotNull(normal.declaration).artifact)
        assertTrue(ExplorerTestCode(index).isTest(file, normal.scope.sourceSet))
        assertTrue(ExplorerTestCode(index).isTest(file, null))
    }

    @Test
    fun `files without stored declarations are decided by their source sets`() {
        val world = RelationsWorld()
        val main = world.main.getValue(":app")
        val tests = world.tests.getValue(":app")
        val production = artifactAt("app/main/Empty.kt", main)
        val test = artifactAt("app/checks/Empty.kt", tests)
        val facts = world.facts().copy(artifacts = listOf(production, test))
        val rule = ExplorerTestCode(WorkspaceMapBuilder(facts).build().explorer)

        assertFalse(rule.isTest(NodeRef.OfArtifact(production.ref), null))
        assertTrue(rule.isTest(NodeRef.OfArtifact(test.ref), null))
    }

    @Test
    fun `a test source set makes a file test code even without flagged declarations`() {
        val world = RelationsWorld()
        val symbol = world.testSymbol(":app", "check")
        val file = NodeRef.OfArtifact(checkNotNull(symbol.declaration).artifact)

        assertTrue(ExplorerTestCode(world.map().explorer).isTest(file, null))
    }

    @Test
    fun `source set ends are test code by their role`() {
        val world = RelationsWorld()
        val rule = ExplorerTestCode(world.map().explorer)

        assertFalse(rule.isTest(NodeRef.OfSourceSet(world.main.getValue(":app").id), null))
        assertTrue(rule.isTest(NodeRef.OfSourceSet(world.tests.getValue(":app").id), null))
    }

    @Test
    fun `module and external ends use the source set named by the link`() {
        val world = RelationsWorld()
        val rule = ExplorerTestCode(world.map().explorer)
        val ends = listOf(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfExternal("maven:example:library"),
        )

        ends.forEach { end ->
            assertFalse(rule.isTest(end, world.main.getValue(":app").id))
            assertTrue(rule.isTest(end, world.tests.getValue(":app").id))
            assertFalse(rule.isTest(end, null))
        }
    }
}
