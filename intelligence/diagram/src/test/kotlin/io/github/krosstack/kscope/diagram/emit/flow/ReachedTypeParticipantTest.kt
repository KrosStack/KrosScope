package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.RepoPath
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ReachedTypeParticipantTest {
    @Test
    fun `queried entities in one file have distinct simple type participants`() {
        val world = FlowWorld()
        val query = world.function("books", world.type("BookDao"))
        val entities = listOf(world.type("Book"), world.type("Author"))
        entities.forEach { id ->
            val symbol = world.world.symbols.getValue(id)
            val site = checkNotNull(symbol.declaration)
            world.world.symbols[id] = symbol.copy(
                declaration = site.copy(artifact = site.artifact.copy(path = RepoPath("src/main/Entities.kt"))),
            )
            world.step(query, id, RelationKind.BINDS, "query-table")
        }

        val sequence = SequenceReading.read(world.flow(query))

        assertEquals(listOf("BookDao", "Author", "Book"), sequence.participants.map { it.label })
    }
}
