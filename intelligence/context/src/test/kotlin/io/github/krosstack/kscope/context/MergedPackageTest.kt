package io.github.krosstack.kscope.context

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.model.context.ContextCandidate
import io.github.krosstack.kscope.model.context.ContextInput
import io.github.krosstack.kscope.model.context.ContextLevel
import io.github.krosstack.kscope.model.context.ContextRole
import io.github.krosstack.kscope.model.context.TokenCount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class MergedPackageTest {
    @Test
    fun `corrected metadata is packaged at compact legacy and unbounded budgets`() {
        val text = "fun first() = 7\nfun second() = 8\n"
        val file = sourceArtifact("source/Sample", text)
        val first = declaration("first", file, TextRange(1, 1, 1, 16), "fun first()").copy(
            certainty = Certainty.PROBABLE,
            evidenceClass = EvidenceClass.BUILD_MODEL,
        )
        val second = declaration("second", file, TextRange(2, 1, 2, 17), "fun second()").copy(
            certainty = Certainty.HEURISTIC,
            evidenceClass = EvidenceClass.CONVENTION,
        )
        val fixture = ContextFixture(listOf(file), listOf(first, second), mapOf(file.ref to text))
        val input = ContextInput(
            "fix",
            listOf(
                ContextCandidate(NodeRef.OfSymbol(first.id), 1.0),
                ContextCandidate(NodeRef.OfSymbol(second.id), 1.0, ContextRole.EDIT),
            ),
        )
        val estimator = CharacterEstimator()

        val packages = listOf(1_000, 8_000, 8_001, 16_000, null).map { budget ->
            val compiler = ContextCompiler(fixture, fixture, estimator)
            compiler.compile(input, ContextLevel.RECOMMENDED, budget?.let(::TokenCount))
        }

        packages.forEach { result ->
            val fragment = result.fragments.single()
            assertEquals(ContextRole.EDIT, fragment.role)
            assertEquals("heuristic convention evidence\nprobable build_model evidence", fragment.evidenceNote)
            assertTrue(result.markdown.contains(requireNotNull(fragment.evidenceNote)))
            assertEquals(estimator.count(result.markdown), result.totalTokens)
            assertTrue(result.budget == null || result.totalTokens.value <= requireNotNull(result.budget).value)
        }
        assertEquals(1, packages.map { it.fragments }.distinct().size)
    }
}
