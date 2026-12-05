package io.github.krosstack.kscope.service.semantic.recovery

import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.OpenOptions
import io.github.krosstack.kscope.service.semantic.FakeSemanticComponents
import io.github.krosstack.kscope.service.semantic.SemanticIndexingMode
import io.github.krosstack.kscope.service.semantic.SemanticTestWorkspace
import io.github.krosstack.kscope.service.semantic.SemanticTestWorkspace.LIB
import io.github.krosstack.kscope.service.semantic.semanticNotice
import io.github.krosstack.kscope.service.status.IndexStatus
import io.github.krosstack.kscope.service.status.status
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SemanticStartupFailureTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `native startup failure is latched across revisions queries and reopenings and appears in status`() {
        SemanticTestWorkspace.create(root)
        val fake = FakeSemanticComponents(root.resolve("components"))
        fake.startFailure = IOException("Native process exited before ready")
        var clock = 0L
        val recovery = SemanticRecovery { clock }
        val options = OpenOptions(semanticIndexing = SemanticIndexingMode.FOREGROUND, semanticRecovery = recovery)
        KrosScope.open(root, options, { null }, semanticComponents = fake).use { scope ->
            val result = scope.scan()
            assertTrue(
                result.diagnostics.entries.any {
                    it.code == "semantic.worker.failed" && it.message.contains(
                        "before ready",
                    )
                },
            )
            clock = 60 * 60_000L
            scope.semantic.invalidate()
            scope.semantic.rank("query")
            repeat(5) { scope.semantic.advance() }
            assertEquals(1, fake.starts)
            assertTrue(scope.semanticNotice().orEmpty().contains("scan with ML"))
        }
        KrosScope.open(
            root,
            options.copy(semanticIndexing = SemanticIndexingMode.OFF),
            { null },
            semanticComponents = fake,
        ).use { scope ->
            scope.scan()
            scope.semantic.rank("query")
            assertFalse(scope.semantic.advance())
            assertEquals(1, fake.starts)
            assertTrue(assertIs<IndexStatus.Present>(scope.status()).semanticNotice.orEmpty().contains("before ready"))
        }
        assertEquals(1, fake.starts)
    }

    @Test
    fun `ML scan resets startup refusal and successful startup clears persisted diagnostic`() {
        SemanticTestWorkspace.create(root)
        val fake = FakeSemanticComponents(root.resolve("components"))
        fake.startFailure = IOException("msvcp140.dll 14.39 requires 14.40")
        SemanticTestWorkspace.open(root, fake, SemanticIndexingMode.FOREGROUND).use { scope ->
            scope.scan()
            assertTrue(scope.semanticNotice().orEmpty().contains("14.39"))
            fake.startFailure = null
            SemanticTestWorkspace.write(root, LIB, "class Lib { fun first() = 9 }\n")
            scope.scan()
            assertEquals(2, fake.starts)
            assertEquals(null, assertIs<IndexStatus.Present>(scope.status()).semanticNotice)
        }
        assertEquals(1, fake.closed)
    }
}
