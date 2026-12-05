package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.WorkspaceLocations
import io.github.krosstack.kscope.spi.graph.GraphReader

internal class WorkspaceNames(val locations: WorkspaceLocations = WorkspaceLocations.SINGLE) {
    fun of(artifact: ArtifactRef): String = locations.pathOf(artifact)

    companion object {
        val SINGLE = WorkspaceNames()

        fun of(graph: GraphReader): WorkspaceNames = WorkspaceNames(WorkspaceLocations(graph.structure().repositories))
    }
}
