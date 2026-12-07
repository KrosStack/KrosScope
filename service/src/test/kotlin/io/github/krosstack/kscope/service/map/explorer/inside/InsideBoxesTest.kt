package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.uses.UsesBorderFixture
import io.github.krosstack.kscope.service.map.sampleMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class InsideBoxesTest {
    @Test
    fun `file facts group thousands and omit a line count of zero`() {
        val world = RelationsWorld()
        val main = world.main.getValue(":app")
        val facts = world.facts().copy(
            artifacts = listOf(
                artifactAt("app/main/Empty.kt", main, lines = 0),
                artifactAt("app/main/Large.kt", main, lines = 29_351),
            ),
        )
        val answer = assertNotNull(WorkspaceMapBuilder(facts).build().explorerInside("s:repo//:app@main"))

        assertEquals(listOf("Empty.kt", "Large.kt"), answer.loose.map { it.label })
        assertEquals(listOf(null, "29,351 lines"), answer.loose.map { it.fact })
        assertEquals(listOf(false, false), answer.loose.map { it.isTestOnly })
    }

    @Test
    fun `a workspace already flattened to one repository uses its direct modules and groups`() {
        val answer = assertNotNull(UsesBorderFixture().map().explorerInside("w:"))

        assertEquals("w:", answer.node)
        assertEquals("module", answer.mode)
        assertEquals(true, answer.declarable)
        assertEquals(listOf("declared", "target"), answer.boxes.map { it.label })
        assertEquals(listOf("imports", "internal", "nested"), answer.loose.map { it.label })
        assertEquals(
            listOf(InsideNode("m:repo//(root files)", "root-files", "Files at the root", icon = "root-files")),
            answer.others,
        )
        assertEquals("not connected", answer.looseTitle)
        assertEquals("also here", answer.othersTitle)
        assertEquals(null, answer.othersMore)
        assertEquals(listOf("0 files", "1 file"), answer.boxes.map { it.fact })
        assertEquals(listOf("1 file", "2 modules", "1 module"), answer.loose.map { it.fact })
    }

    @Test
    fun `a group pictures its direct modules and lifts file links to them`() {
        val answer = assertNotNull(UsesBorderFixture().map().explorerInside("g:w:/repo//:internal"))

        assertEquals("module", answer.mode)
        assertEquals(listOf("one", "two"), answer.boxes.map { it.label })
        assertEquals(listOf("1 file", "1 file"), answer.boxes.map { it.fact })
        assertEquals(listOf("1 use"), answer.arrows.single().counts)
        assertEquals(emptyList(), answer.others)
        assertNull(answer.othersTitle)
    }

    @Test
    fun `a module with source sets shows them and a module without shows its files`() {
        val world = RelationsWorld()
        world.symbol(":app", "A")
        world.testSymbol(":app", "Check")
        val sourceFacts = world.facts()
        val withSources = assertNotNull(
            WorkspaceMapBuilder(sourceFacts.copy(artifacts = sourceFacts.artifacts + artifactAt("app/Extra.kt")))
                .build().explorerInside("m:repo//:app"),
        )
        val facts = world.facts().copy(
            artifacts = listOf(artifactAt("one/Plain.kt")),
            symbols = emptyList(),
            relationships = emptyList(),
        )
        val withoutSources = assertNotNull(WorkspaceMapBuilder(facts).build().explorerInside("m:repo//:one"))

        assertEquals("file", withSources.mode)
        assertEquals(false, withSources.declarable)
        assertEquals(listOf("main", "checks"), withSources.loose.map { it.label })
        assertEquals(listOf(false, true), withSources.loose.map { it.isTestOnly })
        assertEquals(listOf("1 file", "1 file"), withSources.loose.map { it.fact })
        assertEquals(listOf(InsideNode("f:repo//app/Extra.kt", "file", "Extra.kt", icon = "file")), withSources.others)
        assertEquals(listOf("Plain.kt"), withoutSources.loose.map { it.label })
        assertEquals("10 lines", withoutSources.loose.single().fact)
    }

    @Test
    fun `a directory shows file children with their line facts and a source set shortens directory labels`() {
        val map = UsesBorderFixture().map()
        val source = assertNotNull(map.explorerInside("s:repo//:nested:deep:module@main"))
        val id = "d:s:repo//:nested:deep:module@main//nested/deep/module/main/a/b"
        val directory = assertNotNull(map.explorerInside(id))

        assertEquals(listOf("b", "Local.kt"), source.boxes.map { it.label })
        assertEquals(listOf("1 file", "10 lines"), source.boxes.map { it.fact })
        assertEquals(listOf("Nested.kt"), directory.loose.map { it.label })
        assertEquals(listOf("10 lines"), directory.loose.map { it.fact })
        assertEquals("file", directory.mode)
    }

    @Test
    fun `libraries and library groups show their children while files and libraries have no picture`() {
        val map = sampleMap()
        val libraries = assertNotNull(map.explorerInside("L:"))
        val group = assertNotNull(map.explorerInside("g:org.jetbrains"))
        val library = assertNotNull(map.explorerInside("x:maven:org.jetbrains:annotations:24.0"))
        val file = assertNotNull(map.explorerInside("f:repo//README.md"))

        assertEquals(listOf("org.jetbrains", "other"), libraries.loose.map { it.label })
        assertEquals(listOf("1 library", "1 library"), libraries.loose.map { it.fact })
        assertEquals(listOf("annotations"), group.loose.map { it.label })
        assertEquals(listOf(null), group.loose.map { it.fact })
        assertEquals(emptyList(), library.boxes + library.loose)
        assertEquals(emptyList(), file.boxes + file.loose)
        assertNull(map.explorerInside("unknown"))
    }

    @Test
    fun `other children fold at six and all removes the fold`() {
        val world = RelationsWorld(listOf(":outer", ":outer:child"))
        val facts = world.facts().copy(artifacts = (0..15).map { artifactAt("outer/F$it.kt") })
        val map = WorkspaceMapBuilder(facts).build()
        val answer = assertNotNull(map.explorerInside("m:repo//:outer"))

        assertEquals(listOf("child"), answer.loose.map { it.label })
        assertEquals(
            listOf(
                "F0.kt",
                "F1.kt",
                "F10.kt",
                "F11.kt",
                "F12.kt",
                "F13.kt",
            ),
            answer.others.map { it.label },
        )
        assertEquals("+10 more", answer.othersMore)
        val all = assertNotNull(map.explorerInside("m:repo//:outer", InsideLimit.ALL))
        assertEquals(16, all.others.size)
        assertNull(all.othersMore)
    }
}
