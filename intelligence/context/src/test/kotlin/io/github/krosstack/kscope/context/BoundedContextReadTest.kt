package io.github.krosstack.kscope.context

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.context.ContextCandidate
import io.github.krosstack.kscope.model.context.ContextInput
import io.github.krosstack.kscope.model.context.ContextLevel
import io.github.krosstack.kscope.model.context.ContextOmission
import io.github.krosstack.kscope.model.context.ContextOmissionReason
import io.github.krosstack.kscope.model.context.TokenCount
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class BoundedContextReadTest {
    @Test
    fun `grown files are omitted after a bounded read at every budget policy`() {
        val text = "a".repeat(LIMIT + 100)
        val file = sourceArtifact("source/Large", text).copy(sizeBytes = 1)
        val fixture = ContextFixture(listOf(file), emptyList(), mapOf(file.ref to text))
        val requests = mutableListOf<Int>()
        var unboundedReads = 0
        val files = object : WorkspaceFiles by fixture {
            override fun read(ref: ArtifactRef): ByteArray {
                unboundedReads++
                return fixture.read(ref)
            }

            override fun readPrefix(ref: ArtifactRef, maxBytes: Int): ByteArray {
                requests.add(maxBytes)
                return fixture.readPrefix(ref, maxBytes)
            }
        }

        val results = budgets().map { budget ->
            ContextCompiler(fixture, files, CharacterEstimator()).compile(input(file.ref), budget = budget)
        }

        assertTrue(results.all { it.fragments.isEmpty() && it.markdown == "Task: fix\n\n" })
        val expected = List(budgets().size) {
            listOf(ContextOmission(NodeRef.OfArtifact(file.ref), ContextOmissionReason.OVERSIZED))
        }
        assertEquals(expected, results.map { it.omitted })
        assertEquals(0, unboundedReads)
        assertEquals(List(budgets().size) { LIMIT + 1 }, requests)
    }

    @Test
    fun `a file exactly at the byte limit remains complete and hash verified`() {
        val text = "é".repeat(LIMIT / 2)
        val file = sourceArtifact("source/Exact", text)
        val fixture = ContextFixture(listOf(file), emptyList(), mapOf(file.ref to text))

        val result = ContextCompiler(fixture, fixture, CharacterEstimator())
            .compile(input(file.ref), ContextLevel.FULL)

        assertTrue(result.omitted.isEmpty())
        assertEquals(text, result.fragments.single().text)
        assertEquals(CharacterEstimator().count(result.markdown), result.totalTokens)
    }

    @Test
    fun `an unreadable source has an explicit omission at every budget policy`() {
        val file = sourceArtifact("source/Unreadable", "source")
        val fixture = ContextFixture(listOf(file), emptyList(), mapOf(file.ref to "source"))
        val files = object : WorkspaceFiles by fixture {
            override fun read(ref: ArtifactRef): ByteArray = throw IOException("unreadable")
            override fun readPrefix(ref: ArtifactRef, maxBytes: Int): ByteArray = throw IOException("unreadable")
        }

        val results = budgets().map { budget ->
            ContextCompiler(fixture, files, CharacterEstimator()).compile(input(file.ref), budget = budget)
        }

        assertTrue(results.all { it.fragments.isEmpty() })
        val expected = List(budgets().size) {
            listOf(ContextOmission(NodeRef.OfArtifact(file.ref), ContextOmissionReason.UNREADABLE))
        }
        assertEquals(expected, results.map { it.omitted })
    }

    private fun input(ref: ArtifactRef): ContextInput = ContextInput(
        "fix",
        listOf(ContextCandidate(NodeRef.OfArtifact(ref), 1.0)),
    )

    private fun budgets(): List<TokenCount?> = listOf(TokenCount(1_000), TokenCount(8_000), null)

    private companion object {
        const val LIMIT = 2 * 1024 * 1024
    }
}
