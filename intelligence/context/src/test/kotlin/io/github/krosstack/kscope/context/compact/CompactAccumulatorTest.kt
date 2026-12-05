package io.github.krosstack.kscope.context.compact

import io.github.krosstack.kscope.context.CharacterEstimator
import io.github.krosstack.kscope.context.ContextFixture
import io.github.krosstack.kscope.context.ContextMarkdown
import io.github.krosstack.kscope.context.fragment.ContextGraph
import io.github.krosstack.kscope.context.fragment.FragmentMerge
import io.github.krosstack.kscope.context.fragment.SourceDocuments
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

internal class CompactAccumulatorTest {
    @Test
    fun `accumulation preserves fragments omissions prefixes and markdown from the copying packer`() {
        val texts = listOf("large\n".repeat(100), "fun small() = 1\n", "fun other() = 2\n")
        val files = texts.mapIndexed { index, text -> sourceArtifact("source/File$index", text) }
        val fixture = ContextFixture(files, emptyList(), files.zip(texts).associate { it.first.ref to it.second })
        val estimator = CharacterEstimator()
        val graph = ContextGraph(fixture)
        val merge = FragmentMerge(graph, SourceDocuments(fixture), TokenCosts(estimator))
        val fragments = files.zip(texts).map { (file, text) ->
            ContextFragment(
                file.ref, TextRange(1, 1, text.count { it == '\n' } + 1, 1), NodeRef.OfArtifact(file.ref),
                ContextRendering.FILE, ContextRole.READ, 1.0, TokenCount(text.length), text, true,
            )
        }
        val rankings = listOf(emptyList(), fragments, fragments.reversed(), List(512) { fragments.first() })

        val comparisons = rankings.flatMap { ranked ->
            listOf(0, 10, 70, 120, 400, 2_000).map { budget ->
                val expected = CopyingCompactPacker(merge, estimator).pack("t", ranked, TokenCount(budget))
                val actual = CompactPacker(merge, estimator).pack("t", ranked, TokenCount(budget))
                assertEquals(expected, actual, "budget=$budget candidates=${ranked.size}")
                ContextMarkdown.renderContents("t", expected.fragments) to
                    ContextMarkdown.renderContents("t", actual.fragments)
            }
        }

        assertEquals(comparisons.map { it.first }, comparisons.map { it.second })
    }
}
