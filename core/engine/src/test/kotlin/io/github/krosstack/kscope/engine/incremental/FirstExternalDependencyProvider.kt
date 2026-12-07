package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.build.StructuralBuildModelProvider
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.ModuleTrait
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Target
import io.github.krosstack.kscope.model.TargetId
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult

internal class FirstExternalDependencyProvider : BuildModelProvider {
    override val producer = ProducerRef("test.external-dependency", "1")
    override val requiresTrust = false

    override fun provide(request: BuildModelRequest): BuildModelResult {
        val result = StructuralBuildModelProvider().provide(request) as? BuildModelResult.Provided
            ?: return BuildModelResult.NotApplicable
        val model = result.model
        val module = model.modules.single().id
        val modules = model.modules.map { it.copy(traits = setOf(ModuleTrait.KOTLIN_MULTIPLATFORM)) }
        val targets = model.sourceSets.map { sourceSet ->
            val name = sourceSet.name.removeSuffix("Main")
            Target(TargetId("${module.value}#target/$name"), module, name, Platform.JVM)
        }
        val sourceSets = model.sourceSets.map { sourceSet ->
            sourceSet.copy(targets = listOf(targets.single { it.name + "Main" == sourceSet.name }.id))
        }
        val script = request.artifacts.single { it.ref.path.value == "build.gradle.kts" }
        val dependencies = if (String(request.files.read(script.ref)).contains("implementation")) {
            listOf(dependency(module))
        } else {
            emptyList()
        }
        val updated = model.copy(
            modules = modules,
            targets = targets,
            sourceSets = sourceSets,
            dependencies = dependencies,
        )
        return result.copy(model = updated)
    }

    private fun dependency(module: ModuleId): Relationship = Relationship(
        from = NodeRef.OfModule(module),
        kind = RelationKind.DEPENDS_ON,
        subKind = null,
        resolution = Resolution.Resolved(NodeRef.OfExternal("maven:example:library"), Certainty.EXACT),
        evidenceClass = EvidenceClass.BUILD_MODEL,
        site = null,
        scope = Scope(),
        attributes = mapOf("configuration" to "implementation", "version" to "1.0"),
    )
}
