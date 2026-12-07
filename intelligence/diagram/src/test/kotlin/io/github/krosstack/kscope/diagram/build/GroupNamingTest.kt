package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import io.github.krosstack.kscope.diagram.moduleFacts
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.RepoPath
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class GroupNamingTest {
    @Test
    fun `a group named with and without a leading colon opens the same picture`() {
        val facts = moduleFacts(":app", ":core:a", ":core:b")
        facts.links += facts.link(1, 2)
        val bare = build(facts, DiagramRequest(DiagramKind.MODULES, node = "core"))
        val colon = build(facts, DiagramRequest(DiagramKind.MODULES, node = ":core"))
        assertEquals(listOf(":core:a", ":core:b"), bare.nodes.map { it.label })
        assertEquals(StructureMermaid.render(bare), StructureMermaid.render(colon))
    }

    @Test
    fun `repository prefixes depend on the selected picture before any budget cut`() {
        val facts = DiagramFacts().apply {
            clear()
            addModule(":app")
            addModule(":app", repository = 1)
            addModule(":core:app")
            addModule(":feature:app", repository = 1)
            links += link(0, 1)
        }
        val all = build(facts, DiagramRequest(DiagramKind.MODULES))
        assertEquals(listOf("alpha \u203a :app", "beta \u203a :app"), all.nodes.take(2).map { it.label })
        val request = DiagramRequest(DiagramKind.MODULES, node = facts.modules[0].id.value, depth = 0)
        assertEquals(":app", build(facts, request).nodes.single().label)
        val cut = build(facts, request.copy(depth = 1, links = 0))
        assertEquals("alpha \u203a :app", cut.nodes.single().label)
        assertEquals(":core:app", build(facts, request.copy(node = "core")).nodes.single().label)
    }

    @Test
    fun `included build prefixes disappear when its module alone is selected`() {
        val facts = moduleFacts(":app")
        facts.roots += facts.roots.single().copy(
            id = BuildRootId("alpha//build-logic"),
            directory = RepoPath("build-logic"),
        )
        facts.addModule(":app", buildRoot = 1)
        facts.links += facts.link(0, 1)
        val request = DiagramRequest(DiagramKind.MODULES)
        assertEquals(listOf(":app", "build-logic \u203a :app"), build(facts, request).nodes.map { it.label })
        val selected = request.copy(node = facts.modules[1].id.value, depth = 0)
        assertEquals(":app", build(facts, selected).nodes.single().label)
        assertEquals("build-logic \u203a :app", build(facts, selected.copy(depth = 1, links = 0)).nodes.single().label)
    }

    @Test
    fun `a name that is both a module path and a group opens the module`() {
        val facts = moduleFacts(":core", ":core:a", ":core:b")
        facts.links += facts.link(1, 2)
        val module = build(facts, DiagramRequest(DiagramKind.MODULES, node = ":core"))
        assertEquals(listOf(":core"), module.nodes.map { it.label })
        assertEquals(listOf(":core"), module.nodes.filter { it.selected }.map { it.label })
        val group = build(facts, DiagramRequest(DiagramKind.MODULES, node = "core"))
        assertEquals(listOf(":core:a", ":core:b"), group.nodes.map { it.label })
    }

    private fun build(facts: DiagramFacts, request: DiagramRequest): Diagram =
        (DiagramBuilder(DiagramGraph(fixture = facts)).build(request) as DiagramResult.Built).diagram
}
