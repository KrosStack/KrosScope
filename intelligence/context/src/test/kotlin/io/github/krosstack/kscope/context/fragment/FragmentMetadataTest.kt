package io.github.krosstack.kscope.context.fragment

import io.github.krosstack.kscope.context.CharacterEstimator
import io.github.krosstack.kscope.context.ContextFixture
import io.github.krosstack.kscope.context.declaration
import io.github.krosstack.kscope.context.sourceArtifact
import io.github.krosstack.kscope.context.token.TokenCosts
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.model.context.ContextFragment
import io.github.krosstack.kscope.model.context.ContextRendering
import io.github.krosstack.kscope.model.context.ContextRole
import io.github.krosstack.kscope.model.context.TokenCount
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FragmentMetadataTest {
    private val text = "fun first() = 7\n\n\nfun second() = 8\n"
    private val file = sourceArtifact("source/Sample", text)
    private val first = declaration("first", file, TextRange(1, 1, 1, 16), "fun first()")
    private val second = declaration("second", file, TextRange(4, 1, 4, 17), "fun second()")
    private val fixture = ContextFixture(listOf(file), listOf(first, second), mapOf(file.ref to text))
    private val merge = FragmentMerge(ContextGraph(fixture), SourceDocuments(fixture), TokenCosts(CharacterEstimator()))
    private val body = ContextFragment(
        file.ref, first.declaration?.range, NodeRef.OfSymbol(first.id), ContextRendering.DECLARATION,
        ContextRole.READ, 1.0, TokenCount(15), "fun first() = 7", true, "source evidence",
    )

    @Test
    fun `contained spans preserve role priority for every role pair`() {
        val priority = listOf(ContextRole.READ, ContextRole.TEST, ContextRole.BOUNDARY, ContextRole.EDIT)
        val results = priority.flatMapIndexed { left, leftRole ->
            priority.mapIndexed { right, rightRole ->
                val contained = body.copy(
                    range = TextRange(1, 5, 1, 10),
                    role = rightRole,
                    text = "first",
                    tokens = TokenCount(5),
                )
                val merged = merge.normalize(listOf(body.copy(role = leftRole), contained)).single()
                priority[maxOf(left, right)] to merged.role
            }
        }

        assertEquals(results.map { it.first }, results.map { it.second })
    }

    @Test
    fun `absorbed signatures keep their metadata without assigning it to unrelated spans`() {
        val signature = body.copy(
            range = null,
            rendering = ContextRendering.SIGNATURE,
            sourceBacked = false,
            role = ContextRole.EDIT,
            evidenceNote = "heuristic convention evidence",
        )
        val unrelated = body.copy(
            node = NodeRef.OfSymbol(second.id),
            range = second.declaration?.range,
            text = "fun second() = 8",
            tokens = TokenCount(16),
        )

        val result = merge.normalize(listOf(signature, body, unrelated))

        assertEquals(listOf(ContextRole.EDIT, ContextRole.READ), result.map { it.role })
        assertEquals(
            listOf("heuristic convention evidence\nsource evidence", "source evidence"),
            result.map { it.evidenceNote },
        )
    }

    @Test
    fun `covered outlines contribute metadata to all covered spans`() {
        val outline = body.copy(
            node = NodeRef.OfArtifact(file.ref),
            range = null,
            rendering = ContextRendering.OUTLINE,
            sourceBacked = false,
            role = ContextRole.BOUNDARY,
            evidenceNote = "outline evidence",
        )
        val other = body.copy(
            node = NodeRef.OfSymbol(second.id),
            range = second.declaration?.range,
            text = "fun second() = 8",
            tokens = TokenCount(16),
        )

        val result = merge.normalize(listOf(outline, body, other))

        assertEquals(listOf(ContextRole.BOUNDARY, ContextRole.BOUNDARY), result.map { it.role })
        assertEquals(List(2) { "outline evidence\nsource evidence" }, result.map { it.evidenceNote })
    }

    @Test
    fun `duplicate normalized and generated fragments combine metadata deterministically`() {
        val results = listOf(ContextRendering.SIGNATURE, ContextRendering.GENERATED).map { rendering ->
            val original = body.copy(range = null, sourceBacked = false, rendering = rendering)
            val edit = original.copy(role = ContextRole.EDIT, evidenceNote = "heuristic convention evidence")
            val forward = merge.normalize(listOf(original, edit, edit)).single()
            val backward = merge.normalize(listOf(edit, original, original)).single()
            assertEquals(forward, backward)
            forward.role to forward.evidenceNote
        }

        assertEquals(List(2) { ContextRole.EDIT to "heuristic convention evidence\nsource evidence" }, results)
    }

    @Test
    fun `repeated merges deduplicate evidence and retain source bounds and relevance`() {
        val contained = body.copy(
            range = TextRange(1, 5, 1, 10),
            role = ContextRole.EDIT,
            evidenceNote = "heuristic convention evidence",
            relevance = 0.5,
            text = "first",
            tokens = TokenCount(5),
        )
        val once = merge.normalize(listOf(body, contained)).single()

        val twice = merge.normalize(listOf(once, contained)).single()

        assertEquals(body.range, twice.range)
        assertEquals(body.text, twice.text)
        assertEquals(body.relevance, twice.relevance)
        assertEquals(ContextRole.EDIT, twice.role)
        assertEquals("heuristic convention evidence\nsource evidence", twice.evidenceNote)
        assertEquals(once, twice)
    }
}
