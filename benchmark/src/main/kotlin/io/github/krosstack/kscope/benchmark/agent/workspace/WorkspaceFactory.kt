package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.agent.Fingerprint
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal class WorkspaceFactory(
    private val git: GitCli = GitCli(),
    private val move: (Path, Path) -> Unit = { source, target ->
        Files.move(source, target, StandardCopyOption.ATOMIC_MOVE)
    },
    private val pause: (Long) -> Unit = Thread::sleep,
) {
    fun create(source: Path, target: Path): Workspace {
        val prefix = checkedPrefix(source)
        val checkout = target.resolveSibling("${target.fileName}.checkout")
        val listing = Files.createTempFile("kscope-listing", ".txt")
        val index = Files.createTempFile("kscope-index", ".index")
        val snapshot = git.indexedAt(index)
        val fingerprint: String
        try {
            val liveIndex = Path.of(git.output(source, "rev-parse", "--git-path", "index").trim())
            Files.copy(source.resolve(liveIndex), index, StandardCopyOption.REPLACE_EXISTING)
            fingerprint = WorkspaceFactory(snapshot).baseFingerprint(source)
            Files.writeString(listing, snapshot.output(source, "ls-files", "-z"))
            Files.createDirectories(checkout)
            val destination = "--prefix=${checkout.toString().replace('\\', '/')}/"
            snapshot.output(source, "checkout-index", "-z", "--stdin", "-f", destination, input = listing)
            moveCheckout(checkout.resolve(prefix), target)
        } finally {
            Files.deleteIfExists(listing)
            Files.deleteIfExists(index)
            FileTrees.deleteQuietly(checkout)
        }
        return Workspace(target.toRealPath(), git, fingerprint).also(::commitBase)
    }

    fun baseFingerprint(source: Path): String =
        Fingerprint.of(sequenceOf(git.output(source, "ls-files", "-s", "-z").toByteArray(Charsets.UTF_8)))

    fun open(root: Path, fingerprint: String): Workspace = Workspace(root.toRealPath(), git, fingerprint)

    private fun checkedPrefix(source: Path): String {
        val result = git.run(source, "rev-parse", "--show-prefix")
        check(result.succeeded) { "The workspace must lie inside a Git work tree; the index is its base state." }
        return result.stdout.trim().trimEnd('/')
    }

    private fun moveCheckout(source: Path, target: Path) {
        for (attempt in 1..MOVE_ATTEMPTS) {
            try {
                move(source, target)
                return
            } catch (error: AccessDeniedException) {
                if (attempt == MOVE_ATTEMPTS) throw error
                pause(MOVE_RETRY_DELAY_MS)
            }
        }
    }

    private fun commitBase(workspace: Workspace) {
        git.output(workspace.root, "init", "-q")
        git.requireRoot(workspace.root)
        git.output(workspace.root, "add", "-A")
        git.commit(workspace.root, "Base state")
    }

    private companion object {
        const val MOVE_ATTEMPTS = 20
        const val MOVE_RETRY_DELAY_MS = 250L
    }
}
