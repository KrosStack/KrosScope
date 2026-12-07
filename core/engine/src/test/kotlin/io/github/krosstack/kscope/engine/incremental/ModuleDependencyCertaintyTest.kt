package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.RecordingProducer
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.build.StructuralBuildModelProvider
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.descriptorOf
import io.github.krosstack.kscope.engine.kotlinSource
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.SurfaceSynthesizer
import io.github.krosstack.kscope.spi.SynthesisResult
import io.github.krosstack.kscope.spi.SyntheticSource
import kotlin.test.Test
import kotlin.test.assertEquals

class ModuleDependencyCertaintyTest {
    @Test
    fun `dependency certainty changes replace cached synthetic sources`() {
        TestWorkspace().use { workspace ->
            initialize(workspace)
            val producer = RecordingProducer("test.sources", granularity = OwnershipKind.SOURCE_SET)
            val registry = coreRegistry(producer, CertaintySynthesizer(), providers = listOf(DependencyProvider()))
            workspace.engine(registry).use { engine ->
                engine.update()
                assertEquals("class GeneratedEXACT", producer.syntheticSources.single().text)

                workspace.write("b/build.gradle.kts", Certainty.HEURISTIC.name)
                engine.update()

                assertEquals("class GeneratedHEURISTIC", producer.syntheticSources.single().text)
                engine.assertMatchesRebuild()
            }
        }
    }

    @Test
    fun `module units are produced again when only dependency certainty changes`() {
        listOf(Certainty.HEURISTIC, Certainty.PROBABLE).forEach { certainty ->
            TestWorkspace().use { workspace ->
                initialize(workspace)
                val producer = RecordingProducer("test.module-dependencies", granularity = OwnershipKind.MODULE)
                val registry = coreRegistry(producer, providers = listOf(DependencyProvider()))
                workspace.engine(registry).use { engine ->
                    engine.update()
                    producer.calls.clear()

                    workspace.write("b/build.gradle.kts", certainty.name)
                    engine.update()

                    assertEquals(listOf("a"), producer.producedKeys.map { it.substringAfterLast(':') })
                    engine.assertMatchesRebuild()
                }
            }
        }
    }

    private fun initialize(workspace: TestWorkspace) {
        workspace.write("settings.gradle.kts", "include(\":a\", \":b\")\n")
        workspace.write("a/build.gradle.kts", "")
        workspace.write("b/build.gradle.kts", Certainty.EXACT.name)
        workspace.write("a/src/main/kotlin/A.kt", "class A\n")
        workspace.write("b/src/main/kotlin/B.kt", "class B\n")
    }

    private class CertaintySynthesizer : SurfaceSynthesizer {
        override val descriptor = descriptorOf("test.certainty-sources", kotlinSource, OwnershipKind.MODULE)

        override fun synthesize(request: ProduceRequest, sink: FactSink): SynthesisResult {
            request.units.forEach { unit ->
                sink.accept(FactBatch(descriptor.producer, unit.owner, Fingerprint(""), emptyList()))
            }
            val module = request.model.modules.single { it.path == ":a" }
            val sourceSet = request.model.sourceSets.single { it.module == module.id }
            val dependency = request.model.dependencies.single()
            val certainty = (dependency.resolution as Resolution.Resolved).certainty
            val source = SyntheticSource("generated.kt", "kotlin", "class Generated$certainty", sourceSet.id, "test")
            val owner = request.units.single { it.module?.id == module.id }.owner
            return SynthesisResult(mapOf(owner to listOf(source)))
        }
    }

    private class DependencyProvider : BuildModelProvider {
        override val producer = ProducerRef("test.dependency-certainty", "1")
        override val requiresTrust = false

        override fun provide(request: BuildModelRequest): BuildModelResult {
            val structural = StructuralBuildModelProvider().provide(request) as? BuildModelResult.Provided
                ?: return BuildModelResult.NotApplicable
            val script = request.artifacts.single { it.ref.path.value == "b/build.gradle.kts" }
            val certainty = Certainty.valueOf(request.files.read(script.ref).toString(Charsets.UTF_8).trim())
            val modules = structural.model.modules.associate { it.path to it.id }
            val edge = Relationship(
                from = NodeRef.OfModule(modules.getValue(":a")),
                kind = RelationKind.DEPENDS_ON,
                subKind = null,
                resolution = Resolution.Resolved(NodeRef.OfModule(modules.getValue(":b")), certainty),
                evidenceClass = EvidenceClass.BUILD_MODEL,
                site = null,
                scope = Scope(),
                attributes = mapOf("configuration" to "implementation"),
            )
            return structural.copy(model = structural.model.copy(dependencies = listOf(edge)))
        }
    }
}
