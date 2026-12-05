package io.github.krosstack.kscope.retrieval.analysis

import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.retrieval.RetrievalFixture
import io.github.krosstack.kscope.retrieval.RetrievalGraph
import io.github.krosstack.kscope.retrieval.relationship
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ModuleImpactTest {
    @Test
    fun `module impact reaches the callers of the declarations the module owns`() {
        val world = ModuleImpactWorld()
        val library = world.declaration("library", world.library)
        val caller = world.declaration("caller", world.app)
        val declarations = listOf(library, caller)
        val fixture = RetrievalFixture(
            world.files,
            listOf(relationship(NodeRef.OfSymbol(caller.id), NodeRef.OfSymbol(library.id))),
        )
        val reader = object : GraphReader by world.reader(fixture) {
            override fun symbols(query: SymbolQuery) = declarations.filter {
                query.artifact == null || it.declaration?.artifact == query.artifact
            }.take(query.limit)

            override fun symbol(id: SymbolId) = declarations.find { it.id == id }
        }
        val result = ImpactAnalysis(RetrievalGraph(reader)).analyze(":library")

        assertEquals(listOf(NodeRef.OfModule(ModuleId("test//:library"))), result.roots)
        assertEquals(listOf(NodeRef.OfSymbol(caller.id)), result.affected.map { it.node })
        assertEquals(listOf("test//:app", "test//:library"), result.scope.modules.map { it.value })
    }
}
