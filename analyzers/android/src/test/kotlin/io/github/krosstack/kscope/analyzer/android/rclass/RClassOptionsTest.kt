package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.analyzer.android.AndroidArtifactTypes
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.BuildRoot
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.BuildSystem
import io.github.krosstack.kscope.model.ContentHash
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class RClassOptionsTest {
    private val transitive = RepositoryId("transitive")
    private val nonTransitive = RepositoryId("nonTransitive")

    private val files = object : WorkspaceFiles {
        override fun read(ref: ArtifactRef): ByteArray {
            val value = if (ref.repository == transitive) "false" else "true"
            return "android.nonTransitiveRClass=$value\n".toByteArray()
        }

        override fun absolutePath(ref: ArtifactRef): Path = Path.of(ref.path.value)
    }

    private fun propertiesOf(repository: RepositoryId) = Artifact(
        ref = ArtifactRef(repository, RepoPath("gradle.properties")),
        type = AndroidArtifactTypes.gradleProperties,
        contentHash = ContentHash(repository.value),
        sizeBytes = 1,
        lineCount = 1,
        sourceSet = null,
        generated = null,
    )

    private fun rootOf(repository: RepositoryId) =
        BuildRoot(BuildRootId("${repository.value}//"), repository, RepoPath(""), BuildSystem.GRADLE)

    @Test
    fun `the properties of each repository decide for the build roots of that repository`() {
        val options = RClassOptions(
            files,
            listOf(propertiesOf(transitive), propertiesOf(nonTransitive)),
            listOf(rootOf(transitive), rootOf(nonTransitive)),
        )
        assertEquals(RClassTransitivity.TRANSITIVE, options.transitivity(rootOf(transitive).id))
        assertEquals(RClassTransitivity.NON_TRANSITIVE, options.transitivity(rootOf(nonTransitive).id))
    }

    @Test
    fun `absent properties use the default without attempting a read`() {
        val unavailable = object : WorkspaceFiles by files {
            override fun read(ref: ArtifactRef): ByteArray = throw IOException("unavailable")
        }
        val options = RClassOptions(unavailable, emptyList(), listOf(rootOf(transitive)))
        assertEquals(RClassTransitivity.NON_TRANSITIVE, options.transitivity(rootOf(transitive).id))
    }

    @Test
    fun `unreadable properties leave transitivity unresolved and name the input`() {
        val unavailable = object : WorkspaceFiles by files {
            override fun read(ref: ArtifactRef): ByteArray = throw IOException("unavailable")
        }
        val failures = mutableListOf<Artifact>()
        val artifact = propertiesOf(transitive)
        val options = RClassOptions(unavailable, listOf(artifact), listOf(rootOf(transitive))) { failures += it }
        assertEquals(RClassTransitivity.UNRESOLVED, options.transitivity(rootOf(transitive).id))
        assertEquals(listOf(artifact), failures)
    }
}
