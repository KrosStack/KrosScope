package io.github.krosstack.kscope.engine.hashing

import io.github.krosstack.kscope.engine.incremental.ScopeDigests
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import kotlin.test.Test
import kotlin.test.assertEquals

class FingerprintFormatTest {
    @Test
    fun `engine fingerprints include the second format version for variant stamped facts`() {
        val sourceSet = Samples.sourceSet
        val expected = fingerprintOf("engine-variant-scopes:2", originalDefinition(sourceSet))
        val digests = ScopeDigests(emptyList())
        assertEquals(expected.value, digests.definition(sourceSet))
        val unassigned = sourceSet.copy(id = SourceSetId("unassigned"), variants = emptyList())
        assertEquals(originalDefinition(unassigned), digests.definition(unassigned))
    }

    private fun originalDefinition(sourceSet: SourceSet): String =
        digestOf(listOf(KscopeJson.encodeToString(SourceSet.serializer(), sourceSet)))
}
