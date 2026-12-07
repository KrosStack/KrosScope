package io.github.krosstack.kscope.diagram.relation

import io.github.krosstack.kscope.model.RelationKind
import kotlin.test.Test
import kotlin.test.assertEquals

internal class NonNativeBindingsTest {
    @Test
    fun `query bindings describe the queried table in both directions`() {
        assertEquals("queries", LinkWords.outgoing(RelationKind.BINDS, "query-table"))
        assertEquals("is queried by", LinkWords.incoming(RelationKind.BINDS, "query-table"))
    }

    @Test
    fun `AIDL implementation bindings describe implementations without claiming native code`() {
        for (subKind in listOf("implementer", "override", "parcelable-class")) {
            assertEquals("is implemented by", LinkWords.outgoing(RelationKind.BINDS, subKind))
            assertEquals("implements", LinkWords.incoming(RelationKind.BINDS, subKind))
        }
    }

    @Test
    fun `unclassified bindings do not claim native implementations`() {
        assertEquals("binds to", LinkWords.outgoing(RelationKind.BINDS, "entity"))
        assertEquals("is bound from", LinkWords.incoming(RelationKind.BINDS, "entity"))
        assertEquals("binds to", LinkWords.outgoing(RelationKind.BINDS, "future"))
        assertEquals("is bound from", LinkWords.incoming(RelationKind.BINDS, "future"))
    }
}
