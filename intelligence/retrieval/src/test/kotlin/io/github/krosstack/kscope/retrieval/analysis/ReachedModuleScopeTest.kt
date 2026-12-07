package io.github.krosstack.kscope.retrieval.analysis

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.retrieval.RetrievalFixture
import io.github.krosstack.kscope.retrieval.RetrievalIndex
import io.github.krosstack.kscope.retrieval.TaskRetrieval
import io.github.krosstack.kscope.retrieval.relationship
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ReachedModuleScopeTest {
    @Test
    fun `impact scope includes modules reached only through build dependencies`() {
        val world = ModuleImpactWorld()
        val library = NodeRef.OfModule(world.library.id)
        val app = NodeRef.OfModule(world.app.id)
        val edge = relationship(app, library, RelationKind.DEPENDS_ON)
        val fixture = RetrievalFixture(world.files, listOf(edge))

        val result = TaskRetrieval(world.reader(fixture), RetrievalIndex()).impact(":library")

        assertEquals(listOf(app), result.affected.map { it.node })
        assertEquals(listOf(world.app.id, world.library.id), result.scope.modules)
        assertEquals(true, result.scope.crossModule)
        assertEquals(emptyList(), result.scope.sourceSets)
    }

    @Test
    fun `impact scope includes a reached module even when it has no indexed file`() {
        val world = ModuleImpactWorld()
        val edge = relationship(
            NodeRef.OfModule(world.app.id),
            NodeRef.OfModule(world.library.id),
            RelationKind.DEPENDS_ON,
        )
        val fixture = RetrievalFixture(world.files.take(1), listOf(edge))

        val result = TaskRetrieval(world.reader(fixture), RetrievalIndex()).impact(":library")

        assertEquals(listOf(world.app.id, world.library.id), result.scope.modules)
        assertEquals(true, result.scope.crossModule)
    }
}
