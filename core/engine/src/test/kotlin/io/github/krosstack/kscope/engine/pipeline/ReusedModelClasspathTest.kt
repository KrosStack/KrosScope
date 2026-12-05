package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.RecordingProducer
import io.github.krosstack.kscope.engine.build.StructuralBuildModelProvider
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.scanningSample
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult
import kotlin.test.Test
import kotlin.test.assertEquals

/** The structural model, without executing build logic, with a classpath on every source set. */
private class ResolvingProvider : BuildModelProvider {
    override val producer = ProducerRef("test.resolving", "1")
    override val requiresTrust = false

    override fun provide(request: BuildModelRequest): BuildModelResult {
        val provided = StructuralBuildModelProvider().provide(request) as? BuildModelResult.Provided
            ?: return BuildModelResult.NotApplicable
        return provided.copy(classpaths = provided.model.sourceSets.associate { it.id to listOf("/libs/lib.jar") })
    }
}

class ReusedModelClasspathTest {
    @Test
    fun `an unchanged scan reuses every unit of a provider that does not execute build logic and names classpaths`() {
        val producer = RecordingProducer("by-source-set", granularity = OwnershipKind.SOURCE_SET)
        scanningSample(coreRegistry(producer, providers = listOf(ResolvingProvider()))) { _, engine ->
            engine.update()
            val firstClasspaths = producer.classpaths

            val report = engine.update()

            assertEquals(0, report.unitsProduced, "${producer.producedKeys}")
            assertEquals(firstClasspaths, producer.classpaths)
        }
    }
}
