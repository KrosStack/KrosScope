package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.analyzer.android.AndroidArtifactTypes
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.BuildRoot
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import java.io.StringReader
import java.util.Properties

private const val NON_TRANSITIVE_PROPERTY = "android.nonTransitiveRClass"

/** The Gradle properties of each build root decide whether `R` holds the resources of dependencies as well. */
internal class RClassOptions(
    private val files: WorkspaceFiles,
    artifacts: List<Artifact>,
    private val buildRoots: List<BuildRoot>,
    private val onUnreadable: (Artifact) -> Unit = {},
) {
    private val propertyFilesByDirectory: Map<Pair<RepositoryId, String>, Artifact> = artifacts
        .filter { it.type == AndroidArtifactTypes.gradleProperties }
        .associateBy { it.ref.repository to it.ref.path.value.substringBeforeLast('/', "") }

    /** Unreadable properties leave transitivity unresolved; absent properties use the plugin default. */
    fun transitivity(buildRoot: BuildRootId): RClassTransitivity {
        val root = buildRoots.firstOrNull { it.id == buildRoot }
        val file = root?.let { propertyFilesByDirectory[it.repository to it.directory.value] }
        if (file == null) return RClassTransitivity.NON_TRANSITIVE
        return transitivityOf(file)
    }

    private fun transitivityOf(artifact: Artifact): RClassTransitivity = try {
        val properties = Properties().apply {
            load(StringReader(files.read(artifact.ref).toString(Charsets.ISO_8859_1)))
        }
        val value = properties.getProperty(NON_TRANSITIVE_PROPERTY)
        if (value?.trim()?.equals("false", ignoreCase = true) == true) {
            RClassTransitivity.TRANSITIVE
        } else {
            RClassTransitivity.NON_TRANSITIVE
        }
    } catch (_: IOException) {
        onUnreadable(artifact)
        RClassTransitivity.UNRESOLVED
    }
}
