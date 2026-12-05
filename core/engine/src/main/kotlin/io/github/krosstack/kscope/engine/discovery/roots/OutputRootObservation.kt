package io.github.krosstack.kscope.engine.discovery.roots

import io.github.krosstack.kscope.engine.detector.ArtifactClassifier
import io.github.krosstack.kscope.engine.discovery.ArtifactFactory
import io.github.krosstack.kscope.engine.discovery.ContentResult
import io.github.krosstack.kscope.engine.discovery.ContentScanner
import io.github.krosstack.kscope.engine.scope.ScopeFilter
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.spi.ArtifactDetector
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal class OutputRootObservation(
    private val root: Path,
    private val detectors: List<ArtifactDetector>,
    private val scope: ScopeFilter,
) {
    private val factory = ArtifactFactory(ArtifactClassifier(detectors, root))
    private val directories = RootDirectories(root, factory, scope)
    private val outputs = OutputRootInventory(detectors, RepositoryFiles(root), directories, scope)
    private var observed = emptyMap<String, ObservedArtifact>()
    private var roots: List<String>? = null

    fun pathsFor(listed: List<String>): List<String> {
        if (detectors.isEmpty()) return emptyList()
        val current = listed.mapNotNull { path -> observe(path)?.let { path to it } }.toMap()
        if (current != observed || roots == null) {
            roots = outputs.rootsFor(current.values.map { it.artifact }).map { it.directory.value }
            observed = current
        }
        return directories.candidatesIn(roots.orEmpty()).filter { scope.admits(it) { false } }.sorted()
    }

    private fun observe(path: String): ObservedArtifact? = try {
        val attributes = Files.readAttributes(root.resolve(path), BasicFileAttributes::class.java)
        observed[path]?.takeIf { it.matches(attributes) } ?: read(path, attributes)
    } catch (_: IOException) {
        null
    }

    private fun read(path: String, attributes: BasicFileAttributes): ObservedArtifact? =
        (ContentScanner.scan(root.resolve(path)) as? ContentResult.Read)?.let {
            ObservedArtifact(attributes, factory.create(OBSERVATION, path, it.content))
        }

    private companion object {
        val OBSERVATION = Repository(RepositoryId("observation"), "observation", null, null)
    }
}
