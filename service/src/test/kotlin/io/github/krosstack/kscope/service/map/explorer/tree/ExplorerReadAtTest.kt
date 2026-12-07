package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.sampleFacts
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerReadAtTest {
    @Test
    fun `an advancing clock is called exactly once per snapshot and never by tree requests`() {
        val first = Instant.parse("2026-01-02T03:04:05Z")
        val later = first.plusSeconds(9)
        val facts = sampleFacts()
        val clock = AdvancingClock(first)
        val map = WorkspaceMapBuilder(facts, clock).build()
        assertEquals(1, clock.calls)
        assertEquals(first.toString(), map.explorerTree().readAt)
        clock.advance(9)
        assertEquals(first.toString(), map.explorerTree().readAt)
        assertEquals(first.toString(), map.explorerTree().readAt)
        assertEquals(1, clock.calls)
        val next = WorkspaceMapBuilder(facts, clock).build()
        assertEquals(2, clock.calls)
        assertEquals(later.toString(), next.explorerTree().readAt)
        assertTrue(Instant.parse(next.explorerTree().readAt).isAfter(Instant.parse(map.explorerTree().readAt)))
        assertEquals(map.explorerTree().root, next.explorerTree().root)
        assertTrue(MapJson.encode(map.explorerTree()).endsWith("\"readAt\":\"2026-01-02T03:04:05Z\"}"))
        assertEquals(2, clock.calls)
    }

    @Test
    fun `an empty snapshot records its creation instant too`() {
        val instant = Instant.parse("2026-01-02T03:04:05Z")
        val map = WorkspaceMap.empty("workspace", Clock.fixed(instant, ZoneOffset.UTC))

        assertEquals(instant.toString(), map.explorerTree().readAt)
        assertEquals(instant.toString(), map.explorerTree().readAt)
    }
}
