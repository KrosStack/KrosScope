package io.github.krosstack.kscope.analyzer.schema.generator.specs

import io.github.krosstack.kscope.analyzer.schema.SchemaArtifactTypes
import io.github.krosstack.kscope.analyzer.schema.document.YamlReader
import io.github.krosstack.kscope.analyzer.schema.openapi.OpenApiReader
import io.github.krosstack.kscope.analyzer.schema.proto.ProtoFileReader
import io.github.krosstack.kscope.analyzer.schema.proto.ProtoReading
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import java.nio.file.Path

private val specTypes = setOf(SchemaArtifactTypes.openApi, SchemaArtifactTypes.proto)

/**
 * The spec files of every repository of a workspace, OpenAPI documents and proto files, by where they lie on disk. A
 * file that cannot be read or does not parse is no spec file here, because its producer declares nothing for it.
 */
internal class SpecFiles(private val files: WorkspaceFiles, artifacts: List<Artifact>) {
    private val located: List<Pair<Path, Artifact>> = artifacts.filter { it.type in specTypes }
        .sortedWith(compareBy({ it.ref.repository.value }, { it.ref.path.value }))
        .map { files.absolutePath(it.ref).normalize() to it }
    private val parses = HashMap<ArtifactRef, Boolean>()

    fun openApiAt(path: Path): Artifact? = located
        .firstOrNull { (location, artifact) -> artifact.type == SchemaArtifactTypes.openApi && location == path }
        ?.second?.takeIf(::isParsed)

    fun protosBelow(path: Path): List<Artifact> = located
        .filter { (location, artifact) -> artifact.type == SchemaArtifactTypes.proto && location.startsWith(path) }
        .map { it.second }.filter(::isParsed)

    private fun isParsed(artifact: Artifact): Boolean = parses.getOrPut(artifact.ref) {
        val text = try {
            files.read(artifact.ref).toString(Charsets.UTF_8)
        } catch (_: IOException) {
            return@getOrPut false
        }
        when (artifact.type) {
            SchemaArtifactTypes.openApi -> OpenApiReader().read(YamlReader(text).read()) != null
            else -> ProtoFileReader().read(artifact.ref.path.value, text) is ProtoReading.Parsed
        }
    }
}
