package io.github.krosstack.kscope.analyzer.history

import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryPrefixProbeTest {
    @Test
    fun `a workspace directory prefix preserves its leading space`() {
        SyntheticRepository().use { repository ->
            repository.commit("alice", " app/Core.kt" to "1", " app/Util.kt" to "1")
            repository.commit("bob", " app/Core.kt" to "2", " app/Util.kt" to "2")

            val emitted = repository.produce(repository.directory.resolve(" app"))

            assertEquals(2.0, emitted.metricOf("Core.kt", COMMITS))
            assertEquals(2.0, emitted.metricOf("Util.kt", COMMITS))
            val targets = emitted.relationshipsFrom("Core.kt").map { (it.resolution as Resolution.Resolved).target }
            assertEquals(listOf(nodeAt("Util.kt")), targets)
        }
    }
}
