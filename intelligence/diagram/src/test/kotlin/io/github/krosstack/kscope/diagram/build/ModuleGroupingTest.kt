package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.emit.DiagramJson
import io.github.krosstack.kscope.diagram.emit.structure.StructureDot
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import io.github.krosstack.kscope.diagram.groupedFacts
import io.github.krosstack.kscope.diagram.moduleFacts
import io.github.krosstack.kscope.diagram.openedGroupFacts
import io.github.krosstack.kscope.model.BuildRoot
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.BuildSystem
import io.github.krosstack.kscope.model.RepoPath
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ModuleGroupingTest {
    @Test
    fun `the first path part groups nested modules while other paths remain ungrouped`() {
        val diagram = build(moduleFacts(":", ":app", "standalone", ":core:data", ":core:ui"))
        assertEquals(listOf("core"), diagram.groups.map { it.label })
        assertEquals(listOf(":core:data", ":core:ui"), diagram.nodes.filter { it.group != null }.map { it.label })
        assertEquals(
            listOf("root project", ":app", "standalone"),
            diagram.nodes.filter {
                it.group == null
            }.map { it.label },
        )
    }

    @Test
    fun `two repositories keep groups of the same name separate and qualify their labels`() {
        val facts = DiagramFacts().apply {
            clear()
            addModule(":core:a")
            addModule(":app")
            addModule(":core:b", repository = 1)
            addModule(":app", repository = 1)
        }
        val diagram = build(facts)
        assertEquals(
            listOf("alpha", "alpha \u203a core", "beta", "beta \u203a core"),
            diagram.groups.map { it.label },
        )
        assertEquals(4, diagram.groups.map { it.id }.distinct().size)
        assertEquals(
            listOf("alpha \u203a :app", "beta \u203a :app"),
            diagram.nodes.filter { it.label.endsWith(":app") }.map { it.label },
        )
    }

    @Test
    fun `alike module labels use their build root directory before the path`() {
        val facts = moduleFacts(":convention")
        val root = facts.roots.single()
        facts.roots[0] = root.copy(directory = RepoPath("main-build"))
        facts.roots += BuildRoot(
            BuildRootId("alpha//build-logic"),
            root.repository,
            RepoPath("build-logic"),
            BuildSystem.GRADLE,
        )
        facts.addModule(":convention", buildRoot = 1)
        assertEquals(
            listOf("build-logic \u203a :convention", "main-build \u203a :convention"),
            build(facts).nodes.map { it.label }.sorted(),
        )
    }

    @Test
    fun `alike labels prefix only an included build and leave the main build plain`() {
        val facts = moduleFacts(":convention")
        val root = facts.roots.single()
        facts.roots += BuildRoot(
            BuildRootId("alpha//build-logic"),
            root.repository,
            RepoPath("build-logic"),
            BuildSystem.GRADLE,
        )
        facts.addModule(":convention", buildRoot = 1)
        assertEquals(
            listOf(":convention", "build-logic \u203a :convention"),
            build(facts).nodes.map { it.label }.sorted(),
        )
    }

    @Test
    fun `opening a group ignores depth and counts both directions across its boundary`() {
        val diagram = build(openedGroupFacts(), DiagramRequest(DiagramKind.MODULES, node = ":core", depth = 0))
        assertEquals(listOf(":core:a", ":core:b"), diagram.nodes.map { it.label })
        assertEquals(1, diagram.omitted.intoGroup)
        assertEquals(1, diagram.omitted.outOfGroup)
        assertEquals(1, diagram.edges.size)
        assertEquals("core: 2 modules, 1 dependency", diagram.title)
        assertEquals(
            requireNotNull(javaClass.getResource("/modules-group.mmd")).readText(),
            StructureMermaid.render(diagram),
        )
    }

    @Test
    fun `a group name opens that group in every repository`() {
        val facts = groupedFacts()
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, node = "core"))
        assertEquals(27, diagram.nodes.size)
        assertTrue(diagram.nodes.all { it.kind == "module" && ":core:" in it.label })
        assertEquals(1, diagram.omitted.intoGroup)
        assertEquals(2, diagram.omitted.outOfGroup)
    }

    @Test
    fun `forty modules remain individual boxes and forty one collapse to their groups`() {
        assertTrue(build(groupedFacts(40)).nodes.all { it.kind == "module" })
        val diagram = build(groupedFacts())
        assertEquals(listOf("g1", "g2", "g3"), diagram.nodes.map { it.id })
        assertEquals(listOf(14, 14, 13), diagram.nodes.map { it.modules })
        assertEquals(2, diagram.omitted.insideGroups)
        assertEquals(1, diagram.omitted.shortcuts)
        assertEquals(2, diagram.edges.size)
        assertEquals(2, diagram.edges.first().byState.values.sum())
        assertEquals("2 repositories: 41 modules in 3 boxes, 2 of 3 dependencies between them drawn", diagram.title)
        assertEquals(
            requireNotNull(javaClass.getResource("/modules-groups.mmd")).readText(),
            StructureMermaid.render(diagram),
        )
    }

    @Test
    fun `an isolated box moves to not connected only in text and retains its group in json`() {
        val facts = moduleFacts(":app", ":core:a", ":core:alone")
        facts.links += facts.link(0, 1)
        val diagram = build(facts)
        val isolated = diagram.nodes.single { it.label == ":core:alone" }
        assertEquals("g1", isolated.group)
        assertTrue(":core:alone" in DiagramJson.render(diagram))
        assertFalse(diagram.groups.any { it.id == "none" })
        val mermaid = StructureMermaid.render(diagram)
        assertTrue(mermaid.substringAfter("subgraph none").contains(":core:alone"))
        assertFalse(mermaid.substringBefore("subgraph none").contains(":core:alone"))
        val dot = StructureDot.render(diagram)
        assertTrue(dot.substringAfter("subgraph cluster_none").contains(":core:alone"))
    }

    @Test
    fun `a group with only isolated modules moves under not connected beside a connected group`() {
        val facts = moduleFacts(":core:a", ":feature:a", ":feature:b")
        facts.links += facts.link(1, 2)
        val diagram = build(facts)
        assertEquals(2, diagram.groups.size)
        assertFalse("subgraph g1" in StructureMermaid.render(diagram))
        assertFalse("subgraph cluster_g1" in StructureDot.render(diagram))
        assertTrue("subgraph g2" in StructureMermaid.render(diagram))
        assertTrue("subgraph cluster_g2" in StructureDot.render(diagram))
        assertTrue(":core:a" in StructureMermaid.render(diagram).substringAfter("subgraph none"))
        assertTrue(":core:a" in StructureDot.render(diagram).substringAfter("subgraph cluster_none"))
    }

    @Test
    fun `above forty modules a bare module stays a module and a one module group has a singular count`() {
        val facts = moduleFacts(":core:one")
        repeat(40) { facts.addModule(":app$it") }
        val diagram = build(facts)
        assertEquals(40, diagram.nodes.count { it.kind == "module" })
        assertEquals(1, diagram.nodes.single { it.kind == "group" }.modules)
        assertTrue("core<br/>1 module" in StructureMermaid.render(diagram))
        assertEquals("alpha: 41 modules in 41 boxes, 0 dependencies between them", diagram.title)
    }

    private fun build(facts: DiagramFacts, request: DiagramRequest = DiagramRequest(DiagramKind.MODULES)): Diagram =
        (DiagramBuilder(DiagramGraph(fixture = facts)).build(request) as DiagramResult.Built).diagram
}
