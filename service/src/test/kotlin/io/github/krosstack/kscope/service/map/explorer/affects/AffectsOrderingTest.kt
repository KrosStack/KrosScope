package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AffectsOrderingTest {
    @Test
    fun `equally near groups sort by module and equally named rows sort by id`() {
        val fixture = AffectsFixture()
        val world = RelationsWorld()
        world.symbol(":app", "subject")
        val first = world.symbol(":one", "alpha")
        val second = world.symbol(":one", "Alpha")
        val other = world.symbol(":two", "Aardvark")
        val map = world.map()
        val selection = assertNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", null))
        val entries = listOf(other, first, second).map { fixture.entry(it) }
        val answer = assertNotNull(AffectsAnswer(map.explorer, selection).of(fixture.result(entries)))

        assertEquals(listOf(":one", ":two"), answer.groups.map { it.module })
        assertEquals(listOf("Alpha.kt", "alpha.kt"), answer.groups.first().rows.map { it.name })
    }

    @Test
    fun `reached modules now make groups without projecting their files`() {
        val fixture = AffectsFixture()
        val module = fixture.world.modules.getValue(":one")
        val entry = ImpactEntry(NodeRef.OfModule(module.id), 2, "heuristic", emptyList())
        val result = fixture.result(listOf(entry))
        val answer = assertNotNull(AffectsAnswer(fixture.map.explorer, fixture.selection()).of(result))

        assertEquals(":one", answer.groups.single().module)
        assertEquals("2 steps", answer.groups.single().steps)
        assertEquals(listOf("heuristic"), answer.groups.single().tags.map { it.tag })
        assertEquals(emptyList(), answer.groups.single().rows)
        assertEquals(emptyList(), answer.tests)
    }

    @Test
    fun `file rows use only their surest qualifier and exact rows have none`() {
        val fixture = AffectsFixture()
        val entries = listOf(
            fixture.entry(fixture.first, certainty = "heuristic"),
            fixture.entry(fixture.member, certainty = "probable"),
            fixture.entry(fixture.second),
        )
        val answer = assertNotNull(AffectsAnswer(fixture.map.explorer, fixture.selection()).of(fixture.result(entries)))
        val row = answer.groups.first().rows.single()

        assertEquals(listOf("probable"), row.tags.map { it.tag })
        assertEquals(
            listOf("the index found a likely relationship, without an exact resolution"),
            row.tags.map { it.title },
        )
        assertEquals(emptyList(), answer.groups.last().rows.single().tags)
        val json = Json.parseToJsonElement(MapJson.encode(row)).jsonObject
        assertEquals(setOf("node", "name", "icon", "steps", "counts", "tags"), json.keys)
        assertEquals(setOf("tag", "title"), json.getValue("tags").jsonArray.first().jsonObject.keys)
    }

    @Test
    fun `rows sort by their surest displayed distance rather than a nearer heuristic entry`() {
        val fixture = AffectsFixture()
        val other = fixture.world.symbol(":one", "Other")
        val entries = listOf(
            fixture.entry(fixture.first, 3),
            fixture.entry(fixture.member, 1, "heuristic"),
            fixture.entry(other, 2),
        )
        val answer = assertNotNull(
            AffectsAnswer(fixture.world.map().explorer, fixture.selection()).of(fixture.result(entries)),
        )

        assertEquals(listOf("Other.kt", "First.kt"), answer.groups.single().rows.map { it.name })
        assertEquals(listOf("2 steps", "3 steps"), answer.groups.single().rows.map { it.steps })
    }

    @Test
    fun `groups sort by their surest heading distance even with a nearer file row`() {
        val fixture = AffectsFixture()
        val module = NodeRef.OfModule(fixture.world.modules.getValue(":one").id)
        val sourceSet = NodeRef.OfSourceSet(fixture.world.main.getValue(":one").id)
        val entries = listOf(
            ImpactEntry(module, 3, "exact", emptyList()),
            ImpactEntry(sourceSet, 1, "heuristic", emptyList()),
            fixture.entry(fixture.first, 1),
            fixture.entry(fixture.second, 2),
        )
        val answer = assertNotNull(
            AffectsAnswer(fixture.map.explorer, fixture.selection()).of(fixture.result(entries)),
        )

        assertEquals(listOf(":two", ":one"), answer.groups.map { it.module })
        assertEquals(listOf(null, "3 steps"), answer.groups.map { it.steps })
        assertEquals(emptyList(), answer.tests)
    }
}
