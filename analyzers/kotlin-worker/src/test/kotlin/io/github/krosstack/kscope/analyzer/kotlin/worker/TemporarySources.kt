package io.github.krosstack.kscope.analyzer.kotlin.worker

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.ContentHash
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.worker.WorkerFile
import io.github.krosstack.kscope.spi.worker.WorkerModule
import io.github.krosstack.kscope.spi.worker.WorkerSourceSet
import java.nio.file.Files
import java.nio.file.Path

/** Sources written to a temporary directory for the length of a test, as one worker module. */
class TemporarySources : AutoCloseable {
    private val directory: Path = Files.createTempDirectory("kscope-worker-sources")

    fun module(vararg sources: Pair<String, String>): WorkerModule {
        val module = ModuleId("temporary//:module")
        val id = SourceSetId("${module.value}@main")
        val files = sources.map { (name, text) ->
            val path = directory.resolve(name)
            Files.createDirectories(path.parent)
            Files.writeString(path, text)
            WorkerFile(
                ArtifactRef(RepositoryId("temporary"), RepoPath(name)),
                path.toString(),
                ContentHash(Sha256.hex(Files.readAllBytes(path))),
            )
        }
        val sourceSet = WorkerSourceSet(id, module, files, emptyList(), true, Fingerprint("temporary"))
        return WorkerModule(
            name = "module",
            platform = Platform.JVM,
            sourceSets = listOf(sourceSet),
            dependsOn = emptyList(),
            dependencies = emptyList(),
            friends = emptyList(),
            classpath = emptyList(),
        )
    }

    override fun close() {
        directory.toFile().deleteRecursively()
    }
}
