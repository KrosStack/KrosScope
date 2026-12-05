package io.github.krosstack.kscope.analyzer.kotlin.worker.relationships.kotlinrefs

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.analyzeAll
import io.github.krosstack.kscope.analyzer.kotlin.worker.relationships
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CompoundAssignmentAccessTest {
    private val sources = TemporarySources()

    @AfterTest
    fun cleanUp() = sources.close()

    private fun accessesOf(text: String): Map<String, String?> {
        val facts = analyzeAll(sources.module("Subject.kt" to text)).relationships()
        return facts.filter { it.subKind == "read" || it.subKind == "write" }.mapNotNull { relationship ->
            val target = ((relationship.resolution as? Resolution.Resolved)?.target as? NodeRef.OfSymbol)?.id?.value
            target?.let { it.substringAfterLast(' ') to relationship.subKind }
        }.toMap()
    }

    @Test
    fun `a plusAssign operator reads the property and a reassignment writes it`() {
        val accesses = accessesOf(
            """
            package example

            class Bag { operator fun plusAssign(count: Int) {} }

            class Holder {
                val bag = Bag()
                var total = 0
            }

            fun use(holder: Holder) {
                holder.bag += 1
                holder.total += 1
            }
            """.trimIndent(),
        )

        assertEquals("read", accesses.entries.single { "bag" in it.key }.value)
        assertEquals("write", accesses.entries.single { "total" in it.key }.value)
    }
}
