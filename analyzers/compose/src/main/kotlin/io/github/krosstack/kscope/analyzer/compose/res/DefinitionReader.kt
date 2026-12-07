package io.github.krosstack.kscope.analyzer.compose.res

import io.github.krosstack.kscope.analyzer.compose.ComposeArtifactTypes
import io.github.krosstack.kscope.analyzer.compose.ComposeResourceLocations
import io.github.krosstack.kscope.analyzer.compose.ComposeResourceReader
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.spi.AnalysisUnit
import io.github.krosstack.kscope.spi.ProduceRequest
import java.io.IOException

internal class DefinitionReader(private val request: ProduceRequest) {
    private val reader = ComposeResourceReader()
    val unreadable = mutableListOf<Artifact>()

    fun definitionsOf(module: Module, unit: AnalysisUnit): List<OwnedDefinition> =
        unit.artifacts.filter { it.type in ComposeArtifactTypes.named }
            .sortedBy { it.ref.path.value }
            .flatMap { definitionsIn(module, it) }

    private fun definitionsIn(module: Module, artifact: Artifact): List<OwnedDefinition> {
        val sourceSet = request.model.sourceSets.firstOrNull { it.id == artifact.sourceSet }
        val location = ComposeResourceLocations.of(artifact.ref.path.value)
        if (sourceSet == null || location == null || sourceSet.role != SourceSetRole.MAIN) return emptyList()
        return try {
            reader.read(location, request.files.read(artifact.ref), artifact.lineCount).definitions
                .map { OwnedDefinition(module, sourceSet, it) }
        } catch (_: IOException) {
            unreadable += artifact
            emptyList()
        }
    }
}
