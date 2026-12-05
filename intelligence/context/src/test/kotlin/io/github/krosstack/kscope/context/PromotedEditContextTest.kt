package io.github.krosstack.kscope.context

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.GeneratedInfo
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.model.context.ContextCandidate
import io.github.krosstack.kscope.model.context.ContextInput
import io.github.krosstack.kscope.model.context.ContextLevel
import io.github.krosstack.kscope.model.context.ContextRendering
import io.github.krosstack.kscope.model.context.ContextRole
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PromotedEditContextTest {
    private val readText = "fun read() = 1"
    private val editText = "fun edit() = 2"
    private val readFile = sourceArtifact("Read.kt", readText)
    private val editFile = sourceArtifact("Edit.kt", editText)
    private val read = declaration("read", readFile, TextRange(1, 1, 1, readText.length + 1), "fun read()")
    private val edit = declaration("edit", editFile, TextRange(1, 1, 1, editText.length + 1), "fun edit()")
    private val editNode = NodeRef.OfSymbol(edit.id)
    private val generatedFile = sourceArtifact("Generated.kt", "fun generated() = edit()").copy(
        generated = GeneratedInfo("test.generator", editNode),
    )
    private val generated = declaration("generated", generatedFile, TextRange(1, 1, 1, 25), "fun generated()").copy(
        origin = SymbolOrigin.Generated("test.generator", editNode),
    )
    private val boundary = Relationship(
        editNode,
        RelationKind.GENERATES,
        null,
        Resolution.Resolved(NodeRef.OfSymbol(generated.id), Certainty.EXACT),
        EvidenceClass.COMPILER,
        null,
        Scope(),
    )

    @Test
    fun `a promoted boundary keeps the selected edit declaration body`() {
        val fixture = ContextFixture(
            listOf(readFile, editFile, generatedFile),
            listOf(read, edit, generated),
            mapOf(readFile.ref to readText, editFile.ref to editText),
            listOf(boundary),
        )
        val input = ContextInput(
            "edit",
            listOf(ContextCandidate(NodeRef.OfSymbol(read.id), 1.0), ContextCandidate(editNode, 0.6, ContextRole.EDIT)),
            boundaries = listOf(boundary),
        )

        val result = ContextCompiler(fixture, fixture, CharacterEstimator()).compile(input, ContextLevel.RECOMMENDED)
        val fragment = result.fragments.single { it.node == editNode }

        assertEquals(ContextRole.EDIT, fragment.role)
        assertEquals(1.0, fragment.relevance)
        assertEquals(ContextRendering.DECLARATION, fragment.rendering)
        assertEquals(editText, fragment.text)
    }
}
