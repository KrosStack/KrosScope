package io.github.krosstack.kscope.engine.discovery.roots

import io.github.krosstack.kscope.engine.discovery.WorkspaceRepository
import io.github.krosstack.kscope.engine.scope.ScanScope
import io.github.krosstack.kscope.engine.scope.ScopeFilter
import io.github.krosstack.kscope.spi.ArtifactDetector
import java.nio.file.Path

internal class OutputRootObservations {
    private var detectors = emptyList<ArtifactDetector>()
    private var scope = ScanScope.ALL
    private val observations = mutableMapOf<Pair<Path, String>, OutputRootObservation>()

    fun prepare(repositories: List<WorkspaceRepository>, detectors: List<ArtifactDetector>, scope: ScanScope) {
        if (this.detectors != detectors || this.scope != scope) observations.clear()
        this.detectors = detectors
        this.scope = scope
        observations.keys.retainAll(repositories.map { it.root to it.directory.value }.toSet())
    }

    fun pathsFor(repository: WorkspaceRepository, listed: List<String>): List<String> {
        val observation = observations.getOrPut(repository.root to repository.directory.value) {
            OutputRootObservation(repository.root, detectors, ScopeFilter(scope, repository.directory.value))
        }
        return observation.pathsFor(listed)
    }
}
