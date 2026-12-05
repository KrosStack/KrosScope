package io.github.krosstack.kscope.cli.text

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.retrieval.GraphNode
import io.github.krosstack.kscope.retrieval.GraphResult
import io.github.krosstack.kscope.retrieval.GraphScope
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GraphTextTest {
    private val node = NodeRef.OfArtifact(ArtifactRef(RepositoryId("sample"), RepoPath("source")))

    private fun render(resolution: Resolution): String {
        val edge = Relationship(node, RelationKind.REFERENCES, null, resolution, EvidenceClass.TEXTUAL, null, Scope())
        val result = GraphResult(GraphScope.NEIGHBORHOOD, listOf(GraphNode(node, "source")), listOf(edge), false)
        return GraphText.render(result, ResultFixtures.captured())
    }

    @Test
    fun `a target that was never examined is not called unresolved`() {
        val text = render(Resolution.NotAnalysed("Query", ReasonCode("test.scope")))

        assertTrue(text.contains("Query (not analysed)"), text)
        assertFalse(text.contains("(unresolved)"), text)
    }

    @Test
    fun `a target that was looked for and not found is called unresolved`() {
        val text = render(Resolution.Unresolved("Query", ReasonCode("test.missing")))

        assertTrue(text.contains("Query (unresolved)"), text)
    }
}
