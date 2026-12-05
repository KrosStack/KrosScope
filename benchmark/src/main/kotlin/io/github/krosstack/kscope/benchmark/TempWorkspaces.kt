package io.github.krosstack.kscope.benchmark

import io.github.krosstack.kscope.benchmark.agent.workspace.FileTrees
import io.github.krosstack.kscope.benchmark.agent.workspace.GitCli
import java.nio.file.Files
import java.nio.file.Path

internal object TempWorkspaces {
    fun create(source: Path): Path {
        val top = Path.of(GitCli().output(source, "rev-parse", "--show-toplevel").trim()).toRealPath()
        val temp = Files.createTempDirectory("kscope-agent-bench").toRealPath()
        if (temp.startsWith(top)) {
            FileTrees.deleteQuietly(temp)
            error("The temporary directory must lie outside the repository tree.")
        }
        return temp
    }
}
