package io.github.krosstack.kscope.service.map.explorer.sequence

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SequenceLibraryHomeTest {
    private val node = "f:repo//app/main/start.kt"

    @Test
    fun `library type stored with a library origin gets the library icon and no role or place`() {
        val participant = libraryParticipant(isStored = true)

        assertNull(participant.role)
        assertEquals("library", participant.icon)
        assertNull(participant.node)
        assertNull(participant.symbol)
    }

    @Test
    fun `library type missing from the index gets the library icon and no role or place`() {
        val participant = libraryParticipant(isStored = false)

        assertNull(participant.role)
        assertEquals("library", participant.icon)
        assertNull(participant.node)
        assertNull(participant.symbol)
    }

    @Test
    fun `project type keeps its role node and symbol`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        val model = world.symbol(":app", "Model", "kotlin.class")
        val call = world.symbol(":app", "save", owner = model)
        world.link(root, call)
        val map = world.map()
        val sequence = assertNotNull(map.explorerSequence(node, root.id.value))
        val participant = sequence.participants.single { it.label == "Model" }

        assertEquals(Role.CLASS, participant.role)
        assertNull(participant.icon)
        assertEquals(model.id.value, participant.symbol)
        assertEquals(map.explorer.declarations.byId.getValue(model.id.value).branch?.id, participant.node)
    }

    private fun libraryParticipant(isStored: Boolean): SequenceParticipant {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        val descriptor = SymbolDescriptor().namespace("external").type("Library")
        val owner = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor).toSymbolId()
        val id = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor.method("library")).toSymbolId()
        val member = world.symbol(":app", "library").copy(id = id, container = owner)
        world.symbols[world.symbols.lastIndex] = member
        world.link(root, member)
        val facts = world.facts()
        val stored = facts.symbols.map { if (it == member) it.asLibrary() else it } +
            listOfNotNull(libraryType(world, owner.value).takeIf { isStored })
        val map = WorkspaceMapBuilder(facts.copy(symbols = stored)).build()
        val sequence = assertNotNull(map.explorerSequence(node, root.id.value))
        val target = assertNotNull(sequence.steps.single { it.text == "library" }.to)
        return sequence.participants.single { it.key == target }
    }

    private fun libraryType(world: RelationsWorld, id: String): Symbol {
        val type = world.symbol(":app", "Library", "kotlin.class")
        world.symbols.remove(type)
        return type.copy(id = SymbolId(id)).asLibrary()
    }

    private fun Symbol.asLibrary(): Symbol =
        copy(declaration = null, scope = Scope(), origin = SymbolOrigin.Library(null))
}
