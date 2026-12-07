package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeclarationUsesTest {
    @Test
    fun `function callers group by module with test callers behind the fold`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        world.link(world.symbol(":one", "first"), selected)
        world.link(world.symbol(":two", "second"), selected)
        world.link(world.testSymbol(":one", "test"), selected)
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).usedBy

        assertEquals(3, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals(listOf(":one", ":two"), side.groups.map { it.module })
        assertEquals("test", side.tests.single().rows.single().name)
    }

    @Test
    fun `type selection includes member links and lifts peers to their type`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val member = world.symbol(":app", "run", owner = selected)
        val peer = world.symbol(":one", "Peer", "kotlin.class")
        val method = world.symbol(":one", "invoke", owner = peer)
        world.link(member, method)
        world.link(method, member)
        world.link(member, selected)
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        assertEquals(peer.id.value, answer.uses.groups.single().rows.single().symbol)
        assertEquals(peer.id.value, answer.usedBy.groups.single().rows.single().symbol)
        assertEquals(1, (answer.uses.groups + answer.uses.tests).sumOf { it.rows.size })
    }

    @Test
    fun `a constructor peer is the type that it constructs`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        val type = world.symbol(":one", "Peer", "kotlin.class")
        val constructor = world.symbol(":one", "<init>", "kotlin.constructor", type)
        world.link(selected, constructor)
        val row = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))
            .uses.groups.single().rows.single()

        assertEquals(type.id.value, row.symbol)
        assertEquals("Peer", row.name)
    }

    @Test
    fun `outside names count repeats and ignore imports overrides and empty hints`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        repeat(3) { world.open(selected, "launch") }
        world.open(selected, "External", RelationKind.TYPE_USES)
        world.open(selected, "ignored", RelationKind.IMPORTS)
        world.open(selected, "ignored", RelationKind.OVERRIDES)
        world.open(selected, "")
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses
        val outside = checkNotNull(side.outside)

        assertEquals(0, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("+4 outside", outside.label)
        assertEquals(listOf("launch", "External"), outside.names.map { it.name })
        assertEquals(listOf("3 uses", "1 use"), outside.names.map { it.count })
    }

    @Test
    fun `equal row names gain parameter suffixes only on that side`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        val first = world.overload(":one", "parse", "kotlin.String")
        val second = world.overload(":one", "parse", "kotlin.Int")
        world.link(selected, first)
        world.link(selected, second)
        world.link(first, selected)
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        assertEquals(listOf("parse(Int)", "parse(String)"), answer.uses.groups.single().rows.map { it.name })
        assertEquals("parse", answer.usedBy.groups.single().rows.single().name)
    }

    @Test
    fun `structural tags have directional words and do not inflate uses`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        val peer = world.symbol(":one", "other")
        world.link(peer, selected, RelationKind.OVERRIDES)
        world.link(selected, peer, RelationKind.IMPLEMENTS)
        world.link(selected, peer)
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        assertEquals("is overridden by", answer.usedBy.groups.single().rows.single().tags.single().title)
        assertTrue(answer.usedBy.groups.single().rows.single().counts.isEmpty())
        assertEquals(listOf("1 use"), answer.uses.groups.single().rows.single().counts)
        assertEquals("implements", answer.uses.groups.single().rows.single().tags.single().title)
    }

    @Test
    fun `property peers retain the property role inside specialised types`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        val owner = world.symbol(":one", "Contract", "kotlin.interface")
        val property = world.symbol(":one", "state", "kotlin.property", owner)
        world.link(selected, property, RelationKind.REFERENCES)
        val row = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))
            .uses.groups.single().rows.single()

        assertEquals(Role.PROPERTY, row.role)
        assertEquals("Contract.state", row.name)
    }

    @Test
    fun `test flags fold callers in a main source set`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        val caller = world.symbol(":one", "assertion")
        world.symbols[world.symbols.lastIndex] = caller.copy(flags = setOf(SymbolFlag.TEST))
        world.link(caller, selected)
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).usedBy

        assertTrue(side.groups.isEmpty())
        assertEquals("assertion", side.tests.single().rows.single().name)
    }

    @Test
    fun `snapshot declaration index returns all 2500 callers`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "hub")
        repeat(2_500) { world.link(world.symbol(":one", "caller$it"), selected) }
        val map = world.map()
        val side = checkNotNull(map.explorerUses("m:repo//:app", selected.id.value, RowLimit.ALL)).usedBy

        assertEquals("Used by 2,500", side.heading)
        assertEquals(2_500, side.groups.single().rows.size)
    }

    @Test
    fun `a type includes nested members without claiming declarations with a similar name`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val nested = world.symbol(":app", "Nested", "kotlin.class", selected)
        val member = world.symbol(":app", "run", owner = nested)
        val unrelated = world.symbol(":app", "SubjectOther", "kotlin.class")
        val other = world.symbol(":app", "run", owner = unrelated)
        val target = world.symbol(":one", "target")
        world.link(member, target)
        world.link(other, target)
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses

        assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals(listOf("1 use"), side.groups.single().rows.single().counts)
    }

    @Test
    fun `not analysed links retain their written names in the outside fold`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        world.open(selected, "launch")
        world.links += world.links.single().copy(
            resolution = Resolution.NotAnalysed("launch", ReasonCode("test.not-analysed")),
        )
        val outside = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses.outside

        assertEquals("+2 outside", checkNotNull(outside).label)
        assertEquals(OutsideName("launch", "2 uses"), outside.names.single())
    }
}
