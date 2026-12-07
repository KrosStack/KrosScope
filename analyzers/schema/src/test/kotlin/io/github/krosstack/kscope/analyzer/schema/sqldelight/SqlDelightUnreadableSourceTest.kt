package io.github.krosstack.kscope.analyzer.schema.sqldelight

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.spi.AnalysisUnit
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val PATH = "data/db/src/main/sqldelight/com/sample/Sample.sq"

private val unreadable = object : WorkspaceFiles {
    override fun read(ref: ArtifactRef): ByteArray = throw IOException("gone")

    override fun absolutePath(ref: ArtifactRef): Path = Path.of(ref.path.value)
}

class SqlDelightUnreadableSourceTest {
    private val workspace = TestWorkspace(
        mapOf(PATH to "CREATE TABLE t (id INTEGER NOT NULL);\n"),
        listOf(ModuleSpec(":data:db", attributes = mapOf("sqldelight.database.Db.package" to "com.sample"))),
    )

    @Test
    fun `a file that cannot be read is reported and is not an empty file`() {
        val artifact = workspace.artifact(PATH)
        val unit = AnalysisUnit(OwnershipUnit(OwnershipKind.ARTIFACT, PATH), listOf(artifact), null, null)
        val batches = mutableListOf<FactBatch>()
        val request = workspace.request(listOf(unit)).copy(files = unreadable)

        SqlDelightProducer().produce(request) { batches += it }

        val notes = batches.facts().filterIsInstance<Fact.OfDiagnostic>().map { it.value }
        assertEquals(listOf("sqldelight.unreadable"), notes.map { it.code.value })
        assertEquals(DiagnosticSeverity.WARNING, notes.single().severity)
        assertTrue(PATH in notes.single().message)
    }
}
