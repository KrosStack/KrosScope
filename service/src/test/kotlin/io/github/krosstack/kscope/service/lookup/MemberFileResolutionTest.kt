package io.github.krosstack.kscope.service.lookup

import io.github.krosstack.kscope.service.WorkspacePathException
import io.github.krosstack.kscope.service.resolveNode
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MemberFileResolutionTest {
    @Test
    fun `an indexed root file keeps its path when its name also names a member`() {
        MemberWorkspace.within { scope ->
            Files.writeString(scope.workspaceRoot.resolve("Owner.kt"), "package sample\nclass Peer\n")
            scope.scan()

            assertEquals(listOf("sample.Owner.kt"), MemberWorkspace.names(scope, "sample.Owner.kt"))
            assertEquals(listOf("Owner.kt"), scope.resolveNode("Owner.kt").candidates)
            val path = "core/src/main/kotlin/sample/Owner.kt"
            assertEquals(listOf(path), scope.resolveNode(path).candidates)
        }
    }

    @Test
    fun `a file shaped member name resolves when no file has that workspace path`() {
        MemberWorkspace.within { scope ->
            assertEquals(listOf("sample.Owner.kt"), MemberWorkspace.names(scope, "Owner.kt"))
        }
    }

    @Test
    fun `a file without its repository directory is rejected before reading it as a member`() {
        TaskRepositoriesScope.inTwo { scope ->
            Files.writeString(scope.workspaceRoot.resolve("first/Owner.kt"), "package sample\nclass Peer\n")
            Files.writeString(
                scope.workspaceRoot.resolve("first/lib/src/main/kotlin/Owner.kt"),
                "package sample\nclass Owner { fun kt() = Unit }\n",
            )
            scope.scan()

            val failure = assertFailsWith<WorkspacePathException> { scope.resolveNode("Owner.kt") }
            assertEquals(
                "Owner.kt does not name a file of this workspace. Name it with its directory: first/Owner.kt.",
                failure.message,
            )
        }
    }
}
