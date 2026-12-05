package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.AnsweringLinker
import io.github.krosstack.kscope.engine.ReferencingProducer
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.build.AppDependsOnCoreProvider
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.store
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class GatedBuildModelInputTest {
    @Test
    fun `a gated linker runs when only an undeclared build model provider changes`() {
        val provider = AppDependsOnCoreProvider(requiresTrust = true)
        val gated = gatedLinker("referencing")
        val registry = coreRegistry(ReferencingProducer("referencing"), gated, providers = listOf(provider))
        TestWorkspace("gradle-multi").use { workspace ->
            workspace.engine(registry, trusted = true).use { engine ->
                engine.update()
                engine.assertMatchesRebuild()
                val calls = gated.linkCalls
                val declared = engine.store.batches().filter { it.producer.id in gated.inputProducers }
                val model = engine.store.batches().filter { it.producer == provider.producer }

                provider.dependsOnCore = false
                engine.update()

                assertEquals(declared, engine.store.batches().filter { it.producer.id in gated.inputProducers })
                assertNotEquals(model, engine.store.batches().filter { it.producer == provider.producer })
                assertEquals(calls + 1, gated.linkCalls)
                engine.assertMatchesRebuild()
            }
        }
    }

    private fun gatedLinker(input: String): AnsweringLinker = object : AnsweringLinker("m-gated") {
        override val inputProducers: Set<String> = setOf(input)
    }
}
