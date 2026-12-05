package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UnstoredDeclarationUsesTest {
    @Test
    fun `unstored constructors and members lift to their type under the stored peer rules`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        val member = world.symbol(":app", "start", owner = selected)
        val type = SymbolDescriptor().namespace("java").namespace("lang").type("String")
        val descriptors = listOf(type.method("<init>"), type.method("<init>", "String"), type.method("trim"))
        descriptors.forEach { descriptor ->
            val id = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor).toSymbolId()
            world.links += edge(NodeRef.OfSymbol(member.id), NodeRef.OfSymbol(id))
        }
        val map = world.map()
        val functionRows = checkNotNull(map.explorerUses("m:repo//:app", member.id.value)).uses.groups.single().rows
        val typeRows = checkNotNull(map.explorerUses("m:repo//:app", selected.id.value)).uses.groups.single().rows

        assertEquals(listOf("String", "String.trim"), functionRows.map { it.name })
        assertEquals(listOf("2 uses"), functionRows.first().counts)
        assertEquals("String", typeRows.single().name)
        assertEquals(listOf("3 uses"), typeRows.single().counts)
        assertNull(typeRows.single().symbol)
        assertNull(typeRows.single().node)
    }

    @Test
    fun `unstored overloads gain parameter suffixes only on their side`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        listOf("Int", "String").forEach { parameter ->
            val id = SymbolIdentity.library(
                SymbolEcosystem.MAVEN,
                "example:api:1",
                SymbolDescriptor().namespace("p").type("Api").method("parse", parameter),
            ).toSymbolId()
            world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(id))
            if (parameter == "Int") world.links += edge(NodeRef.OfSymbol(id), NodeRef.OfSymbol(selected.id))
        }
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        assertEquals(listOf("Api.parse(Int)", "Api.parse(String)"), answer.uses.groups.single().rows.map { it.name })
        assertEquals("Api.parse", answer.usedBy.groups.single().rows.single().name)
    }
}
