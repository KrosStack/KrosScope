package io.github.krosstack.kscope.service

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

/**
 * Reads the files of the index from the checkout of their repository and refuses any that resolves outside it. A
 * repository registered from elsewhere or recorded by the last scan has its directory in [external]; the real
 * directory is then the boundary. Any other repository is read from its directory in [local], or from [root], and
 * both its directory and its files must stay below the real path of [root]. The real path of each checkout is looked
 * up once; that of a file is looked up at each read, because a directory may be replaced by a link in between.
 */
internal class WorkspaceContent(
    private val root: Path,
    private val known: Set<ArtifactRef>,
    private val local: Map<RepositoryId, Path> = emptyMap(),
    private val external: Map<RepositoryId, Path> = emptyMap(),
) : WorkspaceFiles {
    private val realRoot by lazy { root.toRealPath() }
    private val realCheckouts = ConcurrentHashMap<RepositoryId, Path>()

    override fun read(ref: ArtifactRef): ByteArray = Files.readAllBytes(absolutePath(ref))

    override fun absolutePath(ref: ArtifactRef): Path {
        if (ref !in known) throw IOException("The artifact is not present in this workspace index")
        val checkout = realCheckouts.computeIfAbsent(ref.repository, ::realCheckout)
        val resolved = checkout.resolve(ref.path.value).normalize().toRealPath()
        if (!resolved.startsWith(checkout)) throw IOException("The artifact resolves outside its repository")
        return resolved
    }

    private fun realCheckout(repository: RepositoryId): Path {
        external[repository]?.let { return it.toRealPath() }
        val checkout = (local[repository] ?: root).toRealPath()
        if (!checkout.startsWith(realRoot)) throw IOException("The repository directory resolves outside the workspace")
        return checkout
    }
}

public fun KrosScope.readWorkspaceFiles(): WorkspaceFiles {
    val repositories = graph().structure().repositories
    val external = externalCheckouts.locate(repositories)
    val local = repositories.filter { it.id !in external }
        .associate { it.id to workspaceRoot.resolve(it.directory.value) }
    return WorkspaceContent(workspaceRoot, graph().artifacts().map { it.ref }.toSet(), local, external)
}
