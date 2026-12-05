package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AffectsLimitsTest {
    @Test
    fun `eight affected files and tests give separate counted button labels`() {
        val fixture = AffectsFixture()
        val world = RelationsWorld()
        val subject = world.symbol(":app", "Subject", "kotlin.class")
        val production = (1..8).map { world.symbol(":one", "File$it") }
        val tests = (1..8).map { world.testSymbol(":one", "Check$it") }
        val map = world.map()
        val selection = assertNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", subject.id.value))
        val result = fixture.result((production + tests).map { fixture.entry(it) })
        val first = assertNotNull(AffectsAnswer(map.explorer, selection).of(result))
        val all = assertNotNull(AffectsAnswer(map.explorer, selection).of(result, RowLimit.ALL))

        assertEquals(6, first.groups.single().rows.size)
        assertEquals("+2 more", first.groups.single().more)
        assertEquals(6, first.tests.single().rows.size)
        assertEquals("+2 more", first.tests.single().more)
        assertEquals(8, all.groups.single().rows.size)
        assertEquals(8, all.tests.single().rows.size)
        assertNull(all.groups.single().more)
        assertNull(all.tests.single().more)
    }

    @Test
    fun `seven affected rows retain step and name order without hiding one row`() {
        val fixture = AffectsFixture()
        val world = RelationsWorld()
        val subject = world.symbol(":app", "subject")
        val symbols = listOf("z", "echo", "Delta", "charlie", "Bravo", "alpha", "nearest")
            .map { world.symbol(":one", it) }
        val result = fixture.result(symbols.map { fixture.entry(it, if (it.name == "nearest") 1 else 2) })
        val map = world.map()
        val selection = assertNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", subject.id.value))
        val builder = AffectsAnswer(map.explorer, selection)
        val first = assertNotNull(builder.of(result))
        val all = assertNotNull(builder.of(result, RowLimit.ALL))

        assertEquals(
            listOf("nearest.kt", "alpha.kt", "Bravo.kt", "charlie.kt", "Delta.kt", "echo.kt", "z.kt"),
            first.groups.single().rows.map { it.name },
        )
        assertEquals(null, first.groups.single().more)
        assertEquals(7, all.groups.single().rows.size)
        assertEquals("z.kt", all.groups.single().rows.last().name)
        assertEquals(null, all.groups.single().more)
        assertEquals(false, MapJson.encode(all).contains("\"more\""))
    }

    @Test
    fun `the cut counts distinct files rather than affected declarations`() {
        val fixture = AffectsFixture()
        val world = RelationsWorld()
        val subject = world.symbol(":app", "subject")
        val symbols = (0..5_000).map { world.symbol(":one", "File$it") }
        val map = world.map()
        val selection = assertNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", subject.id.value))
        val result = fixture.result(symbols.map { fixture.entry(it) })
        val builder = AffectsAnswer(map.explorer, selection)
        val answer = assertNotNull(builder.of(result, RowLimit.ALL))
        val boundary = assertNotNull(builder.of(result.copy(affected = result.affected.take(5_000)), RowLimit.ALL))

        assertEquals("The list was cut at 5,000 files.", answer.cut)
        assertEquals(5_000, answer.groups.single().rows.size)
        assertNull(boundary.cut)
        assertEquals(5_000, boundary.groups.single().rows.size)
    }

    @Test
    fun `artifact JSON now includes file icons and module nodes with absent empty defaults`() {
        val fixture = AffectsFixture()
        val artifact = checkNotNull(fixture.first.declaration).artifact
        val result = fixture.result(listOf(ImpactEntry(NodeRef.OfArtifact(artifact), 1, "exact", emptyList())))
        val answer = assertNotNull(AffectsAnswer(fixture.map.explorer, fixture.selection()).of(result))

        val empty = assertNotNull(AffectsAnswer(fixture.map.explorer, fixture.selection()).of(fixture.result()))
        assertEquals(
            "{\"subject\":\"Subject\",\"groups\":[{\"module\":\":one\",\"rows\":[" +
                "{\"node\":\"f:repo//one/main/First.kt\",\"name\":\"First.kt\",\"icon\":\"file\"," +
                "\"steps\":\"1 step\"}]," +
                "\"node\":\"m:repo//:one\"}]}",
            MapJson.encode(answer),
        )
        assertEquals(
            "{\"subject\":\"Subject\",\"finding\":" +
                "\"Nothing else in the project is affected by changing this declaration.\"}",
            MapJson.encode(empty),
        )
    }

    @Test
    fun `seven test rows are never folded and all omits more`() {
        val fixture = AffectsFixture()
        val world = RelationsWorld()
        world.symbol(":app", "subject")
        val tests = (1..7).map { world.testSymbol(":one", "Check$it") }
        val map = world.map()
        val selection = assertNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", null))
        val result = fixture.result(tests.map { fixture.entry(it) })
        val builder = AffectsAnswer(map.explorer, selection)
        val first = assertNotNull(builder.of(result))
        val all = assertNotNull(builder.of(result, RowLimit.ALL))

        assertEquals(emptyList(), first.groups)
        assertEquals((1..7).map { "Check$it.kt" }, first.tests.single().rows.map { it.name })
        assertEquals(null, first.tests.single().more)
        assertEquals((1..7).map { "Check$it.kt" }, all.tests.single().rows.map { it.name })
        assertEquals(null, all.tests.single().more)
        assertEquals(false, MapJson.encode(all).contains("\"more\""))
    }

    @Test
    fun `many declarations in one file do not trigger the global file cut`() {
        val fixture = AffectsFixture()
        val world = RelationsWorld()
        val subject = world.symbol(":app", "Subject", "kotlin.class")
        val owner = world.symbol(":one", "Holder", "kotlin.class")
        val members = (0..5_000).map { world.symbol(":one", "member$it", owner = owner) }
        val map = world.map()
        val selection = assertNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", subject.id.value))
        val result = fixture.result(members.map { fixture.entry(it) })
        val answer = assertNotNull(AffectsAnswer(map.explorer, selection).of(result))

        assertNull(answer.cut)
        assertEquals("Holder.kt", answer.groups.single().rows.single().name)
        assertEquals(listOf("5,001 declarations"), answer.groups.single().rows.single().counts)
        assertEquals(null, answer.groups.single().more)
    }
}
