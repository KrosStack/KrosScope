package io.github.krosstack.kscope.service.map.explorer.inside.pair

import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.fileOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideRowOrderTest {
    @Test
    fun `equal row names are ordered by both endpoint identities after both labels`() {
        val world = RelationsWorld()
        val from = listOf("app/main/a/Same.kt", "app/main/z/Same.kt")
        val to = listOf("one/main/a/Target.kt", "one/main/z/Target.kt")
        val paths = from.flatMap { a -> to.map { b -> a to b } }
        val facts = world.facts().copy(
            artifacts = from.map { artifactAt(it, world.main.getValue(":app")) } +
                to.map { artifactAt(it, world.main.getValue(":one")) },
            relationships = paths.reversed().map { (a, b) -> edge(fileOf(a), fileOf(b)) },
        )
        val answer = assertNotNull(
            WorkspaceMapBuilder(facts).build().explorerInsidePair("w:", "m:repo//:app", "m:repo//:one"),
        )

        assertEquals(List(4) { "Same.kt" to "Target.kt" }, answer.rows.map { it.from.label to it.to.label })
        assertEquals(
            listOf(
                "f:repo//app/main/a/Same.kt" to "f:repo//one/main/a/Target.kt",
                "f:repo//app/main/a/Same.kt" to "f:repo//one/main/z/Target.kt",
                "f:repo//app/main/z/Same.kt" to "f:repo//one/main/a/Target.kt",
                "f:repo//app/main/z/Same.kt" to "f:repo//one/main/z/Target.kt",
            ),
            answer.rows.map { it.from.node to it.to.node },
        )
        assertEquals(List(4) { listOf("1 use") }, answer.rows.map { it.counts })
        assertEquals(null, answer.more)
    }
}
