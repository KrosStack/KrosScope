package io.github.krosstack.kscope.service.graph

import io.github.krosstack.kscope.retrieval.TaskRetrieval
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.ServiceJson
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModuleImpactClosureTest {
    private val sample = SampleWorkspace("tests")

    @AfterTest
    fun cleanUp() {
        sample.close()
    }

    @Test
    fun `the impact of a module reaches what the whole graph reaches`() {
        KrosScope.open(sample.root).use { service ->
            service.scan()
            val graph = service.graph()
            val whole = TaskRetrieval(graph, service.searchIndex())
            val modules = graph.structure().modules
            assertTrue(modules.isNotEmpty())
            val queries = modules.flatMap { listOf(it.path, it.id.value) }
            assertTrue(queries.any { whole.impact(it).affected.isNotEmpty() })
            queries.forEach { query ->
                assertEquals(ServiceJson.encode(whole.impact(query)), ServiceJson.encode(service.impact(query)), query)
            }
        }
    }
}
