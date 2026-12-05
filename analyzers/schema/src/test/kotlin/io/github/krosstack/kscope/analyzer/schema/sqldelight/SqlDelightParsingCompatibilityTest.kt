package io.github.krosstack.kscope.analyzer.schema.sqldelight

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.SymbolicReference
import kotlin.test.Test
import kotlin.test.assertEquals

class SqlDelightParsingCompatibilityTest {
    @Test
    fun `an unsupported qualifier emits no table references`() {
        assertEquals(emptyList(), referencesFor("SELECT absent.t.id FROM absent.t"))
    }

    @Test
    fun `a supported qualifier retains its table read reference`() {
        val references = referencesFor("SELECT main.t.id FROM main.t")

        assertEquals(listOf("t"), references.map { it.key })
        assertEquals(listOf("read"), references.map { it.subKind })
        assertEquals(listOf("sqldelight.table"), references.map { it.namespace })
    }

    private fun referencesFor(query: String): List<SymbolicReference> {
        val path = "data/db/src/main/sqldelight/com/example/Item.sq"
        val text = "CREATE TABLE t (id INTEGER NOT NULL);\nq:\n$query;\n"
        val workspace = TestWorkspace(mapOf(path to text), listOf(ModuleSpec(":data:db")))
        return workspace.produce(SqlDelightProducer()).facts().filterIsInstance<Fact.OfSymbolicReference>()
            .map { it.value }
    }
}
