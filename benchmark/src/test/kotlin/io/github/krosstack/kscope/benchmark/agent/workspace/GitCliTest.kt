package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.TemporaryRepositoryTest
import io.github.krosstack.kscope.benchmark.TestGit
import kotlin.test.Test
import kotlin.test.assertEquals

class GitCliTest : TemporaryRepositoryTest("kscope-git-cli-test") {
    @Test
    fun `git calls enable long paths over repository configuration`() {
        val git = TestGit.cli()
        git.output(base, "init", "-q")
        git.output(base, "config", "core.longpaths", "false")

        assertEquals("true", git.output(base, "config", "--get", "core.longpaths").trim())
    }
}
